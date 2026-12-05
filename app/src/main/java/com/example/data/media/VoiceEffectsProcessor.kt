package com.example.data.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class VoiceEffect(val key: String, val emoji: String) {
    NORMAL("normal", "🎙️"),
    ROBOT("robot", "🤖"),
    CHIPMUNK("chipmunk", "🐿️"),
    DEEP("deep", "🦁"),
    ECHO("echo", "🏔️"),
}

/**
 * 100% free, zero-dependency offline PCM DSP processor + AAC(.m4a)/WAV encoder.
 */
object VoiceEffectsProcessor {
    const val SAMPLE_RATE_16K = 16_000
    internal const val MAX_OUTPUT_BYTES = 380_000
    private const val MAX_CODEC_IDLE_ITERATIONS = 400

    fun applyEffect(
        samples: ShortArray,
        effect: VoiceEffect,
        sampleRate: Int = SAMPLE_RATE_16K,
    ): ShortArray {
        if (samples.isEmpty() || effect == VoiceEffect.NORMAL) return samples
        return when (effect) {
            VoiceEffect.NORMAL -> samples
            VoiceEffect.ROBOT -> applyRobotEffect(samples, sampleRate)
            VoiceEffect.CHIPMUNK -> resampleLinear(samples, speedRatio = 1.42)
            VoiceEffect.DEEP -> resampleLinear(samples, speedRatio = 0.76)
            VoiceEffect.ECHO -> applyEchoEffect(samples, sampleRate)
        }
    }

    internal fun applyRobotEffect(samples: ShortArray, sampleRate: Int): ShortArray {
        val out = ShortArray(samples.size)
        val modFreq = 34.0
        for (i in samples.indices) {
            val t = i.toDouble() / sampleRate.toDouble()
            val carrier = 0.65 + 0.35 * sin(2.0 * PI * modFreq * t)
            // Subtle quantization + metallic ring modulation
            val raw = (samples[i] * carrier).roundToInt()
            val quantized = (raw / 256) * 256
            out[i] = quantized.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    internal fun applyEchoEffect(samples: ShortArray, sampleRate: Int): ShortArray {
        val delaySamples = (sampleRate * 0.19).roundToInt().coerceAtLeast(1)
        val out = ShortArray(samples.size + delaySamples)
        for (i in out.indices) {
            var acc = if (i < samples.size) samples[i].toDouble() else 0.0
            if (i >= delaySamples && (i - delaySamples) < samples.size) {
                acc += samples[i - delaySamples] * 0.48
            }
            if (i >= delaySamples * 2 && (i - delaySamples * 2) < samples.size) {
                acc += samples[i - delaySamples * 2] * 0.22
            }
            out[i] = acc.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    internal fun resampleLinear(samples: ShortArray, speedRatio: Double): ShortArray {
        if (samples.size < 2 || speedRatio <= 0.0) return samples
        val outLen = (samples.size / speedRatio).roundToInt().coerceIn(1, samples.size * 2)
        val out = ShortArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * speedRatio
            val idx = srcPos.toInt().coerceIn(0, samples.lastIndex)
            val nextIdx = (idx + 1).coerceAtMost(samples.lastIndex)
            val frac = srcPos - idx
            val interp = samples[idx] * (1.0 - frac) + samples[nextIdx] * frac
            out[i] = interp.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    fun buildWavBytes(samples: ShortArray, sampleRate: Int = SAMPLE_RATE_16K): ByteArray {
        val dataBytes = samples.size * 2
        val totalSize = 44 + dataBytes
        val buf = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)
        // RIFF header
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(36 + dataBytes)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        // fmt subchunk
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16) // PCM chunk size
        buf.putShort(1) // PCM format = 1
        buf.putShort(1) // mono
        buf.putInt(sampleRate)
        buf.putInt(sampleRate * 2) // byte rate
        buf.putShort(2) // block align
        buf.putShort(16) // bits per sample
        // data subchunk
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataBytes)
        for (sample in samples) {
            buf.putShort(sample)
        }
        return buf.array()
    }

    internal fun buildBoundedFallbackWavBytes(
        samples: ShortArray,
        sampleRate: Int = SAMPLE_RATE_16K,
        maxBytes: Int = MAX_OUTPUT_BYTES,
    ): ByteArray {
        if (samples.isEmpty()) return buildWavBytes(ShortArray(1), sampleRate)
        val rawByteSize = 44L + samples.size.toLong() * 2L
        if (rawByteSize <= maxBytes.toLong()) {
            return buildWavBytes(samples, sampleRate)
        }
        val maxSamples = ((maxBytes - 44) / 2).coerceAtLeast(1)
        val step = samples.size.toDouble() / maxSamples.toDouble()
        val downsampled = ShortArray(maxSamples) { idx ->
            val srcIdx = (idx * step).toInt().coerceIn(0, samples.lastIndex)
            samples[srcIdx]
        }
        val adjustedRate = (sampleRate / step).roundToInt().coerceIn(1_600, sampleRate)
        return buildWavBytes(downsampled, adjustedRate)
    }

    fun encodeM4aOrCompactWav(
        context: Context,
        samples: ShortArray,
        sampleRate: Int = SAMPLE_RATE_16K,
    ): ByteArray {
        val m4aPrimary = runCatching {
            encodeToAacM4aBytes(context, samples, sampleRate, bitRate = 24_000)
        }.getOrNull()
        if (m4aPrimary != null && m4aPrimary.isNotEmpty() && m4aPrimary.size <= MAX_OUTPUT_BYTES) {
            return m4aPrimary
        }
        val m4aCompact = runCatching {
            encodeToAacM4aBytes(context, samples, sampleRate, bitRate = 16_000)
        }.getOrNull()
        if (m4aCompact != null && m4aCompact.isNotEmpty() && m4aCompact.size <= MAX_OUTPUT_BYTES) {
            return m4aCompact
        }
        return buildBoundedFallbackWavBytes(samples, sampleRate, MAX_OUTPUT_BYTES)
    }

    private fun encodeToAacM4aBytes(
        context: Context,
        samples: ShortArray,
        sampleRate: Int,
        bitRate: Int = 24_000,
    ): ByteArray {
        val outFile = File(context.cacheDir, "fx_enc_${System.currentTimeMillis()}.m4a")
        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        try {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                1,
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }
            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()
            val pcmBytes = ByteArray(samples.size * 2).also { arr ->
                ByteBuffer.wrap(arr).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
            }

            var inputOffset = 0
            var inputDone = false
            var outputDone = false
            var presentationTimeUs = 0L
            var idleIterations = 0

            while (!outputDone) {
                var madeProgress = false
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        madeProgress = true
                        val inBuf = codec.getInputBuffer(inIdx)
                        inBuf?.clear()
                        if (inputOffset >= pcmBytes.size) {
                            codec.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                presentationTimeUs,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            val chunkSize = minOf(inBuf?.remaining() ?: 0, pcmBytes.size - inputOffset)
                            inBuf?.put(pcmBytes, inputOffset, chunkSize)
                            val chunkSamples = chunkSize / 2
                            codec.queueInputBuffer(inIdx, 0, chunkSize, presentationTimeUs, 0)
                            inputOffset += chunkSize
                            presentationTimeUs += (chunkSamples * 1_000_000L) / sampleRate
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        madeProgress = true
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        madeProgress = true
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
                if (madeProgress) {
                    idleIterations = 0
                } else {
                    idleIterations++
                    if (idleIterations > MAX_CODEC_IDLE_ITERATIONS) {
                        throw IllegalStateException("AAC encoder timed out without EOS")
                    }
                }
            }
            muxer.stop()
            muxerStarted = false
            return outFile.readBytes()
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { outFile.delete() }
        }
    }

    fun decodeBase64AudioHeaderSniff(bytes: ByteArray): String {
        if (bytes.size >= 4 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        ) {
            return "wav"
        }
        return "m4a"
    }
}
