package com.example.data.nearby

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class MorsePulseKind {
    SIGNAL,
    INTRA_CHAR_GAP,
    LETTER_GAP,
    WORD_GAP,
}

data class MorsePulseStep(
    val kind: MorsePulseKind,
    val units: Int,
    val symbol: Char? = null,
) {
    val isLightOn: Boolean get() = kind == MorsePulseKind.SIGNAL
}

object MorseCodeCodec {
    private val MORSE_MAP = mapOf(
        'A' to ".-",
        'B' to "-...",
        'C' to "-.-.",
        'D' to "-..",
        'E' to ".",
        'F' to "..-.",
        'G' to "--.",
        'H' to "....",
        'I' to "..",
        'J' to ".---",
        'K' to "-.-",
        'L' to ".-..",
        'M' to "--",
        'N' to "-.",
        'O' to "---",
        'P' to ".--.",
        'Q' to "--.-",
        'R' to ".-.",
        'S' to "...",
        'T' to "-",
        'U' to "..-",
        'V' to "...-",
        'W' to ".--",
        'X' to "-..-",
        'Y' to "-.--",
        'Z' to "--..",
        '0' to "-----",
        '1' to ".----",
        '2' to "..---",
        '3' to "...--",
        '4' to "....-",
        '5' to ".....",
        '6' to "-....",
        '7' to "--...",
        '8' to "---..",
        '9' to "----.",
        '.' to ".-.-.-",
        ',' to "--..--",
        '?' to "..--..",
        '!' to "-.-.--",
        '/' to "-..-.",
        '-' to "-....-",
        '@' to ".--.-.",
        '+' to ".-.-.",
        '=' to "-...-",
    )

    fun normalizeInput(raw: String): String {
        val sb = StringBuilder()
        var lastWasSpace = true
        for (ch in raw.uppercase()) {
            when {
                MORSE_MAP.containsKey(ch) -> {
                    sb.append(ch)
                    lastWasSpace = false
                }
                ch.isWhitespace() && !lastWasSpace -> {
                    sb.append(' ')
                    lastWasSpace = true
                }
            }
        }
        return sb.toString().trim()
    }

    fun encodeTextToMorse(raw: String): String {
        val clean = normalizeInput(raw)
        if (clean.isBlank()) return ""
        val words = clean.split(' ').filter { it.isNotBlank() }
        return words.joinToString(" / ") { word ->
            word.mapNotNull { MORSE_MAP[it] }.joinToString(" ")
        }
    }

    fun buildTimeline(raw: String): List<MorsePulseStep> {
        val clean = normalizeInput(raw)
        if (clean.isBlank()) return emptyList()
        val steps = mutableListOf<MorsePulseStep>()
        val words = clean.split(' ').filter { it.isNotBlank() }
        words.forEachIndexed { wordIdx, word ->
            val letters = word.mapNotNull { MORSE_MAP[it] }
            letters.forEachIndexed { charIdx, code ->
                code.forEachIndexed { symIdx, symbol ->
                    val units = if (symbol == '-') 3 else 1
                    steps.add(MorsePulseStep(MorsePulseKind.SIGNAL, units = units, symbol = symbol))
                    if (symIdx < code.lastIndex) {
                        steps.add(MorsePulseStep(MorsePulseKind.INTRA_CHAR_GAP, units = 1))
                    }
                }
                if (charIdx < letters.lastIndex) {
                    steps.add(MorsePulseStep(MorsePulseKind.LETTER_GAP, units = 3))
                }
            }
            if (wordIdx < words.lastIndex) {
                steps.add(MorsePulseStep(MorsePulseKind.WORD_GAP, units = 7))
            }
        }
        return steps
    }

    fun unitMillisForWpm(wpm: Int): Long = (1200L / wpm.coerceIn(5, 25)).coerceAtLeast(45L)
}

class MorseTransmitter(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val flashCameraId: String? = runCatching {
        cameraManager?.cameraIdList?.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
    }.getOrNull()

    private val _isTransmitting = MutableStateFlow(false)
    val isTransmitting: StateFlow<Boolean> = _isTransmitting.asStateFlow()

    private val _isLightOn = MutableStateFlow(false)
    val isLightOn: StateFlow<Boolean> = _isLightOn.asStateFlow()

    private val _activeStepIndex = MutableStateFlow(-1)
    val activeStepIndex: StateFlow<Int> = _activeStepIndex.asStateFlow()

    private var txJob: Job? = null

    fun hasCameraFlash(): Boolean = flashCameraId != null

    fun start(
        text: String,
        wpm: Int = 10,
        playSound: Boolean = true,
        loop: Boolean = false,
    ) {
        stop()
        val timeline = MorseCodeCodec.buildTimeline(text)
        if (timeline.isEmpty()) return

        val unitMs = MorseCodeCodec.unitMillisForWpm(wpm)
        val dotPcm = if (playSound) buildSineTonePcm(unitMs) else null
        val dashPcm = if (playSound) buildSineTonePcm(unitMs * 3L) else null

        _isTransmitting.value = true
        txJob = scope.launch {
            try {
                do {
                    timeline.forEachIndexed { idx, step ->
                        if (!isActive || !_isTransmitting.value) return@launch
                        _activeStepIndex.value = idx
                        val durationMs = unitMs * step.units
                        if (step.isLightOn) {
                            setTorch(true)
                            _isLightOn.value = true
                            if (playSound) {
                                val pcm = if (step.units >= 3) dashPcm else dotPcm
                                if (pcm != null) {
                                    playStaticPcm(pcm, durationMs)
                                } else {
                                    delay(durationMs)
                                }
                            } else {
                                delay(durationMs)
                            }
                            setTorch(false)
                            _isLightOn.value = false
                        } else {
                            setTorch(false)
                            _isLightOn.value = false
                            delay(durationMs)
                        }
                    }
                    if (loop && isActive && _isTransmitting.value) {
                        delay(unitMs * 7L)
                    }
                } while (loop && isActive && _isTransmitting.value)
            } finally {
                setTorch(false)
                _isLightOn.value = false
                _activeStepIndex.value = -1
                _isTransmitting.value = false
            }
        }
    }

    fun stop() {
        _isTransmitting.value = false
        txJob?.cancel()
        txJob = null
        setTorch(false)
        _isLightOn.value = false
        _activeStepIndex.value = -1
    }

    fun dispose() {
        stop()
        scope.cancel()
    }

    private fun setTorch(on: Boolean) {
        val camId = flashCameraId ?: return
        runCatching { cameraManager?.setTorchMode(camId, on) }
    }

    private fun buildSineTonePcm(durationMs: Long): ShortArray {
        val sampleRate = 22050
        val count = ((sampleRate * durationMs) / 1000L).toInt().coerceAtLeast(100)
        val fadeSamples = (sampleRate * 5) / 1000
        val freq = 780.0
        return ShortArray(count) { i ->
            val env = when {
                i < fadeSamples -> i.toDouble() / fadeSamples.coerceAtLeast(1)
                i > count - fadeSamples -> (count - i).toDouble() / fadeSamples.coerceAtLeast(1)
                else -> 1.0
            }.coerceIn(0.0, 1.0)
            val sample = sin(2.0 * PI * freq * i / sampleRate) * 0.55 * env * Short.MAX_VALUE
            sample.roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private suspend fun playStaticPcm(samples: ShortArray, durationMs: Long) {
        val sampleRate = 22050
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
        }.getOrNull()

        if (track == null) {
            delay(durationMs)
            return
        }

        try {
            track.write(samples, 0, samples.size)
            track.play()
            delay(durationMs)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }
}
