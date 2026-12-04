package com.example.data.media

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import android.util.LruCache
import android.webkit.MimeTypeMap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import com.example.R
import com.example.data.model.AudioRouteOption
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.CopyOnWriteArraySet

private const val MEDIA_TAG = "ChatMediaHelper"
private const val MAX_IMAGE_EDGE_PX = 960
private const val MAX_MEDIA_BASE64_CHARS = 480_000
private const val MAX_HARD_BASE64_CHARS = 540_000
private const val AVATAR_EDGE_PX = 240
private const val MAX_AVATAR_BASE64_CHARS = 75_000
private const val MAX_AVATAR_HARD_CHARS = 110_000
private const val MAX_VOICE_DURATION_MS = 90_000
private const val MAX_VOICE_DURATION_SEC = 90L

object ChatImageCodec {
    fun createCameraPhotoUri(context: Context): Pair<Uri, File> {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val file = File(dir, "fw_cam_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return uri to file
    }

    suspend fun compressUriToBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = readUriBytes(context, uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected photo."))
            val exifRotation = readExifRotationDegrees(rawBytes)
            val decoded = decodeBitmapFromBytesOrUri(context, uri, rawBytes, MAX_IMAGE_EDGE_PX * 2)
                ?: return@withContext Result.failure(IllegalArgumentException("Could not decode selected photo."))

            val oriented = rotateBitmapIfNeeded(decoded, exifRotation)
            if (oriented !== decoded) decoded.recycle()

            val encoded = encodeBitmapWithinLimit(
                source = oriented,
                edgeSteps = listOf(MAX_IMAGE_EDGE_PX, 720, 540, 400),
                targetChars = MAX_MEDIA_BASE64_CHARS,
                hardMaxChars = MAX_HARD_BASE64_CHARS,
                startQuality = 82,
                minQuality = 36,
            )
            oriented.recycle()

            if (encoded.isNullOrBlank()) {
                Result.failure(IllegalArgumentException("Image is too large even after compression."))
            } else {
                Result.success(encoded)
            }
        } catch (e: Exception) {
            Log.e(MEDIA_TAG, "Photo compression failed", e)
            Result.failure(e)
        }
    }

    suspend fun compressUriToAvatarBase64(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = readUriBytes(context, uri)
                ?: return@withContext Result.failure(IllegalArgumentException("Unable to read selected photo."))
            val exifRotation = readExifRotationDegrees(rawBytes)
            val decoded = decodeBitmapFromBytesOrUri(context, uri, rawBytes, AVATAR_EDGE_PX * 4)
                ?: return@withContext Result.failure(IllegalArgumentException("Could not decode selected photo."))

            val oriented = rotateBitmapIfNeeded(decoded, exifRotation)
            if (oriented !== decoded) decoded.recycle()

            val minSide = minOf(oriented.width, oriented.height).coerceAtLeast(1)
            val cropX = ((oriented.width - minSide) / 2).coerceAtLeast(0)
            val cropY = ((oriented.height - minSide) / 2).coerceAtLeast(0)
            val squared = Bitmap.createBitmap(oriented, cropX, cropY, minSide, minSide)
            if (squared !== oriented) oriented.recycle()

            val encoded = encodeBitmapWithinLimit(
                source = squared,
                edgeSteps = listOf(AVATAR_EDGE_PX, 180, 144),
                targetChars = MAX_AVATAR_BASE64_CHARS,
                hardMaxChars = MAX_AVATAR_HARD_CHARS,
                startQuality = 80,
                minQuality = 35,
            )
            squared.recycle()

            if (encoded.isNullOrBlank()) {
                Result.failure(IllegalArgumentException("Avatar photo is too large even after compression."))
            } else {
                Result.success(encoded)
            }
        } catch (e: Exception) {
            Log.e(MEDIA_TAG, "Avatar compression failed", e)
            Result.failure(e)
        }
    }

    private fun readUriBytes(context: Context, uri: Uri): ByteArray? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.readBytes()
            }?.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            Log.w(MEDIA_TAG, "Failed to read URI bytes: $uri", e)
            null
        }
    }

    private fun decodeBitmapFromBytesOrUri(
        context: Context,
        uri: Uri,
        rawBytes: ByteArray,
        targetMaxDim: Int,
    ): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOpts)
        if (boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
            var sampleSize = 1
            while (
                boundsOpts.outWidth / sampleSize > targetMaxDim ||
                boundsOpts.outHeight / sampleSize > targetMaxDim
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)?.let { return it }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val maxSide = maxOf(info.size.width, info.size.height)
                    if (maxSide > targetMaxDim && targetMaxDim > 0) {
                        val scale = targetMaxDim.toFloat() / maxSide.toFloat()
                        val w = (info.size.width * scale).toInt().coerceAtLeast(1)
                        val h = (info.size.height * scale).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(w, h)
                    }
                }
            }.onFailure { err ->
                Log.w(MEDIA_TAG, "ImageDecoder fallback failed", err)
            }
        }
        return BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
    }

    private fun encodeBitmapWithinLimit(
        source: Bitmap,
        edgeSteps: List<Int>,
        targetChars: Int,
        hardMaxChars: Int,
        startQuality: Int,
        minQuality: Int,
    ): String? {
        var bestEncoded: String? = null
        for (edge in edgeSteps) {
            val scaled = scaleDownIfNeeded(source, edge)
            var quality = startQuality
            while (quality >= minQuality) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (bestEncoded == null || encoded.length < bestEncoded.length) {
                    bestEncoded = encoded
                }
                if (encoded.length <= targetChars) {
                    if (scaled !== source) scaled.recycle()
                    return encoded
                }
                quality -= 10
            }
            if (scaled !== source) scaled.recycle()
        }
        return bestEncoded?.takeIf { it.isNotBlank() && it.length <= hardMaxChars }
    }

    private fun readExifRotationDegrees(rawBytes: ByteArray): Int {
        return try {
            ByteArrayInputStream(rawBytes).use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            }
        } catch (_: Exception) {
            0
        }
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun isRemoteUrl(data: String?): Boolean {
        val trimmed = data?.trim().orEmpty()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    private val imageBitmapCache = object : LruCache<String, ImageBitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            val bytes = value.asAndroidBitmap().allocationByteCount
            return (bytes / 1024).coerceAtLeast(1)
        }
    }

    private fun cacheKeyForBase64(base64: String): String {
        val len = base64.length
        val head = base64.take(32)
        val mid = if (len > 96) {
            val midStart = (len / 2) - 16
            base64.substring(midStart, midStart + 32)
        } else {
            ""
        }
        val tail = base64.takeLast(32)
        return "$len:$head:$mid:$tail"
    }

    fun getCachedImageBitmap(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank() || isRemoteUrl(base64)) return null
        return imageBitmapCache.get(cacheKeyForBase64(base64))
    }

    suspend fun decodeBase64ToImageBitmapCached(base64: String?): ImageBitmap? {
        if (base64.isNullOrBlank() || isRemoteUrl(base64)) return null
        val key = cacheKeyForBase64(base64)
        imageBitmapCache.get(key)?.let { return it }
        val decoded = withContext(Dispatchers.Default) {
            decodeBase64ToBitmap(base64, maxDisplayEdgePx = MAX_IMAGE_EDGE_PX)?.asImageBitmap()
        } ?: return null
        imageBitmapCache.put(key, decoded)
        return decoded
    }

    fun decodeBase64ToBitmap(base64: String, maxDisplayEdgePx: Int = 0): Bitmap? {
        if (isRemoteUrl(base64)) return null
        val payload = base64.trim().let { raw ->
            val markerIdx = raw.indexOf(";base64,")
            if (raw.startsWith("data:", ignoreCase = true) && markerIdx >= 0) {
                raw.substring(markerIdx + 8)
            } else {
                raw
            }
        }
        if (payload.isBlank()) return null
        return try {
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            if (maxDisplayEdgePx > 0) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDisplayEdgePx ||
                    bounds.outHeight / sampleSize > maxDisplayEdgePx
                ) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            } else {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        } catch (e: Exception) {
            Log.w(MEDIA_TAG, "Failed to decode photo bytes", e)
            null
        }
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxEdge && h <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH, filter = true)
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var audioRecord: AudioRecord? = null
    private var captureThread: Thread? = null
    private var pcmBuffer: ByteArrayOutputStream? = null
    private val bufferLock = Any()

    @Volatile
    private var isCapturing: Boolean = false

    @Volatile
    private var latestAmplitude: Float = 0.08f

    private var startedAtMillis: Long = 0L

    fun start(): Boolean {
        return try {
            cancel()
            val sampleRate = VoiceEffectsProcessor.SAMPLE_RATE_16K
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val record = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { record.release() }
                return false
            }

            val stream = ByteArrayOutputStream(sampleRate * 4)
            synchronized(bufferLock) {
                pcmBuffer = stream
            }
            audioRecord = record
            latestAmplitude = 0.08f
            startedAtMillis = System.currentTimeMillis()
            isCapturing = true
            record.startRecording()

            val maxPcmBytes = MAX_VOICE_DURATION_SEC.toInt() * sampleRate * 2
            val thread = Thread {
                val chunk = ShortArray(1024)
                val byteChunk = ByteArray(chunk.size * 2)
                while (isCapturing) {
                    val read = try {
                        record.read(chunk, 0, chunk.size)
                    } catch (_: Exception) {
                        -1
                    }
                    if (read > 0) {
                        var sumSq = 0.0
                        var outIdx = 0
                        for (i in 0 until read) {
                            val s = chunk[i]
                            sumSq += s.toDouble() * s.toDouble()
                            byteChunk[outIdx++] = (s.toInt() and 0xFF).toByte()
                            byteChunk[outIdx++] = ((s.toInt() shr 8) and 0xFF).toByte()
                        }
                        val rms = kotlin.math.sqrt(sumSq / read.toDouble())
                        latestAmplitude = (rms.toFloat() / 9000f).coerceIn(0.08f, 1f)

                        synchronized(bufferLock) {
                            val activeStream = pcmBuffer
                            if (activeStream != null && activeStream.size() < maxPcmBytes) {
                                val remaining = maxPcmBytes - activeStream.size()
                                activeStream.write(byteChunk, 0, minOf(outIdx, remaining))
                            }
                        }
                    } else if (read < 0) {
                        break
                    }
                }
            }.apply {
                name = "FaizoVoicePcmCapture"
                isDaemon = true
                start()
            }
            captureThread = thread
            true
        } catch (se: SecurityException) {
            Log.e(MEDIA_TAG, "Missing microphone permission for AudioRecord", se)
            cancel()
            false
        } catch (e: Exception) {
            Log.e(MEDIA_TAG, "Failed to start voice note recording", e)
            cancel()
            false
        }
    }

    fun readAmplitudeNormalized(): Float {
        return if (isCapturing) latestAmplitude.coerceIn(0.08f, 1f) else 0.08f
    }

    fun stopAndExtractPcm(): Pair<ShortArray, Long>? {
        val activeRecord = audioRecord ?: return null
        val elapsedSec = ((System.currentTimeMillis() - startedAtMillis) / 1000L)
            .coerceIn(1L, MAX_VOICE_DURATION_SEC)
        return try {
            isCapturing = false
            runCatching { activeRecord.stop() }
            captureThread?.join(450L)
            captureThread = null
            runCatching { activeRecord.release() }
            audioRecord = null

            val rawBytes = synchronized(bufferLock) {
                val bytes = pcmBuffer?.toByteArray() ?: ByteArray(0)
                pcmBuffer = null
                bytes
            }
            val sampleCount = rawBytes.size / 2
            if (sampleCount < 1600) {
                return null
            }
            val samples = ShortArray(sampleCount)
            java.nio.ByteBuffer.wrap(rawBytes, 0, sampleCount * 2)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
                .get(samples)
            val pcmDurationSec = (sampleCount.toLong() / VoiceEffectsProcessor.SAMPLE_RATE_16K.toLong())
                .coerceAtLeast(1L)
            val resolvedSec = maxOf(elapsedSec, pcmDurationSec).coerceIn(1L, MAX_VOICE_DURATION_SEC)
            samples to resolvedSec
        } catch (e: Exception) {
            Log.w(MEDIA_TAG, "Failed to stop voice note recorder", e)
            cancel()
            null
        }
    }

    fun stopAndEncodeBase64(): Pair<String, Long>? {
        val (samples, elapsedSec) = stopAndExtractPcm() ?: return null
        return try {
            val encodedBytes = VoiceEffectsProcessor.encodeM4aOrCompactWav(context, samples)
            val b64 = Base64.encodeToString(encodedBytes, Base64.NO_WRAP)
            if (b64.length <= MAX_HARD_BASE64_CHARS) b64 to elapsedSec else null
        } catch (e: Exception) {
            Log.w(MEDIA_TAG, "Failed to encode voice note", e)
            null
        }
    }

    fun cancel() {
        isCapturing = false
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        try {
            captureThread?.join(250L)
        } catch (_: Exception) {
        }
        captureThread = null
        try {
            audioRecord?.release()
        } catch (_: Exception) {
        } finally {
            audioRecord = null
        }
        synchronized(bufferLock) {
            pcmBuffer = null
        }
        latestAmplitude = 0.08f
    }
}

class VoiceNotePlayer(private val context: Context) {
    private var mediaPlayer: MediaPlayer? = null
    private var activeTempFile: File? = null

    private val _playingMessageId = MutableStateFlow<String?>(null)
    val playingMessageId: StateFlow<String?> = _playingMessageId.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    fun togglePlay(messageId: String, mediaData: String) {
        if (_playingMessageId.value == messageId) {
            val player = mediaPlayer
            if (player != null) {
                try {
                    if (_isPaused.value) {
                        player.start()
                        _isPaused.value = false
                        return
                    } else if (player.isPlaying) {
                        player.pause()
                        _isPaused.value = true
                        updateProgress()
                        return
                    }
                } catch (e: Exception) {
                    Log.w(MEDIA_TAG, "Failed to toggle pause/resume", e)
                }
            }
            stop()
            return
        }
        stop()
        try {
            if (ChatImageCodec.isRemoteUrl(mediaData)) {
                val player = MediaPlayer().apply {
                    setDataSource(mediaData)
                    setOnCompletionListener { stop() }
                    setOnErrorListener { _, _, _ ->
                        stop()
                        true
                    }
                    setOnPreparedListener { mp ->
                        _durationMs.value = mp.duration.toLong().coerceAtLeast(0L)
                        _currentPositionMs.value = 0L
                        _isPaused.value = false
                        mp.start()
                    }
                    prepareAsync()
                }
                mediaPlayer = player
                _playingMessageId.value = messageId
                _isPaused.value = false
                _progress.value = 0f
                _currentPositionMs.value = 0L
                _durationMs.value = 0L
                return
            }

            val bytes = Base64.decode(mediaData, Base64.DEFAULT)
            val ext = VoiceEffectsProcessor.decodeBase64AudioHeaderSniff(bytes)
            val tempFile = File(context.cacheDir, "play_$messageId.$ext")
            tempFile.writeBytes(bytes)
            activeTempFile = tempFile

            val player = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                setOnCompletionListener {
                    stop()
                }
                setOnErrorListener { _, _, _ ->
                    stop()
                    true
                }
                prepare()
                _durationMs.value = duration.toLong().coerceAtLeast(0L)
                _currentPositionMs.value = 0L
                _isPaused.value = false
                start()
            }
            mediaPlayer = player
            _playingMessageId.value = messageId
            _isPaused.value = false
            _progress.value = 0f
        } catch (e: Exception) {
            Log.e(MEDIA_TAG, "Voice note playback failed", e)
            stop()
        }
    }

    fun seekToFraction(messageId: String, fraction: Float) {
        if (_playingMessageId.value != messageId) return
        val player = mediaPlayer ?: return
        try {
            val dur = player.duration.coerceAtLeast(0)
            if (dur > 0) {
                val clamped = fraction.coerceIn(0f, 1f)
                val targetMs = (dur * clamped).toInt().coerceIn(0, dur)
                player.seekTo(targetMs)
                _durationMs.value = dur.toLong()
                _currentPositionMs.value = targetMs.toLong()
                _progress.value = clamped
            }
        } catch (e: Exception) {
            Log.w(MEDIA_TAG, "Voice seek failed", e)
        }
    }

    fun updateProgress() {
        val player = mediaPlayer ?: return
        try {
            val dur = player.duration
            if (dur > 0) {
                _durationMs.value = dur.toLong()
                val pos = player.currentPosition.coerceIn(0, dur)
                _currentPositionMs.value = pos.toLong()
                if (player.isPlaying || _isPaused.value) {
                    _progress.value = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun stop() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        activeTempFile?.let { file ->
            runCatching { file.delete() }
        }
        activeTempFile = null
        _playingMessageId.value = null
        _isPaused.value = false
        _progress.value = 0f
        _currentPositionMs.value = 0L
        _durationMs.value = 0L
    }
}

object IncomingRingtoneCoordinator {
    private val activeControllers = CopyOnWriteArraySet<VoiceCallAudioController>()

    fun register(controller: VoiceCallAudioController) {
        activeControllers.add(controller)
    }

    fun unregister(controller: VoiceCallAudioController) {
        activeControllers.remove(controller)
    }

    fun stopActiveRingtone() {
        activeControllers.forEach { controller ->
            runCatching { controller.stopRingtone() }
        }
    }
}

class VoiceCallAudioController(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var ringtone: Ringtone? = null
    private var ringtonePlayer: MediaPlayer? = null
    private var ringbackJob: Job? = null
    private var ringbackToneGenerator: ToneGenerator? = null
    private val toneLock = Any()
    private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var previousMode: Int = AudioManager.MODE_NORMAL
    private var previousSpeaker: Boolean = false
    private var activeSession: Boolean = false
    private var hasUserChangedRoute: Boolean = false
    private var audioFocusRequest: AudioFocusRequest? = null
    private var legacyFocusGranted: Boolean = false
    private var callbackRegistered: Boolean = false
    private var commListenerRegistered: Boolean = false

    private val _availableAudioRoutes = MutableStateFlow(listOf(AudioRouteOption.SPEAKER, AudioRouteOption.EARPIECE))
    val availableAudioRoutes: StateFlow<List<AudioRouteOption>> = _availableAudioRoutes.asStateFlow()

    private val _activeAudioRoute = MutableStateFlow(AudioRouteOption.EARPIECE)
    val activeAudioRoute: StateFlow<AudioRouteOption> = _activeAudioRoute.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutesAndAutoSwitchIfPreferred()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutesAndAutoSwitchIfPreferred()
        }
    }

    private val commDeviceListener: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        AudioManager.OnCommunicationDeviceChangedListener { device ->
            val mapped = mapDeviceInfoToRoute(device)
            if (mapped != null) {
                _activeAudioRoute.value = mapped
            }
        }
    } else {
        null
    }

    private val focusChangeListener = AudioManager.OnAudioFocusChangeListener { /* keep call route managed cleanly */ }

    private fun hasBluetoothConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun startAudioSession(speakerOn: Boolean) {
        stopRingtone()
        audioManager?.let { am ->
            val isNewSession = !activeSession
            if (isNewSession) {
                previousMode = am.mode
                @Suppress("DEPRECATION")
                previousSpeaker = am.isSpeakerphoneOn
                activeSession = true
                hasUserChangedRoute = false
                runCatching { am.isMicrophoneMute = false }
            }
            requestCallAudioFocus(am)
            if (am.mode != AudioManager.MODE_IN_COMMUNICATION) {
                runCatching { am.mode = AudioManager.MODE_IN_COMMUNICATION }
            }
            registerDeviceListeners(am)
            refreshAvailableRoutes()
            if (isNewSession || !hasUserChangedRoute) {
                val routes = _availableAudioRoutes.value
                val initialRoute = when {
                    AudioRouteOption.BLUETOOTH in routes && hasBluetoothConnectPermission() -> AudioRouteOption.BLUETOOTH
                    AudioRouteOption.WIRED_HEADSET in routes -> AudioRouteOption.WIRED_HEADSET
                    speakerOn -> AudioRouteOption.SPEAKER
                    else -> AudioRouteOption.EARPIECE
                }
                if (isNewSession || _activeAudioRoute.value != initialRoute) {
                    applyAudioRoute(am, initialRoute)
                }
            }
        }
    }

    private fun requestCallAudioFocus(am: AudioManager) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (audioFocusRequest == null) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                    val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(attrs)
                        .setAcceptsDelayedFocusGain(true)
                        .setOnAudioFocusChangeListener(focusChangeListener)
                        .build()
                    am.requestAudioFocus(req)
                    audioFocusRequest = req
                }
            } else if (!legacyFocusGranted) {
                @Suppress("DEPRECATION")
                val res = am.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_VOICE_CALL,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
                )
                legacyFocusGranted = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }
    }

    private fun abandonCallAudioFocus(am: AudioManager) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { req ->
                    am.abandonAudioFocusRequest(req)
                }
                audioFocusRequest = null
            } else if (legacyFocusGranted) {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(focusChangeListener)
                legacyFocusGranted = false
            }
        }
    }

    fun refreshAvailableRoutes() {
        val am = audioManager ?: return
        val detected = linkedSetOf<AudioRouteOption>()
        runCatching {
            val devices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                am.availableCommunicationDevices
            } else {
                am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
            }
            devices.forEach { info ->
                mapDeviceInfoToRoute(info)?.let { detected.add(it) }
            }
        }
        detected.add(AudioRouteOption.SPEAKER)
        detected.add(AudioRouteOption.EARPIECE)
        val ordered = listOf(
            AudioRouteOption.BLUETOOTH,
            AudioRouteOption.WIRED_HEADSET,
            AudioRouteOption.SPEAKER,
            AudioRouteOption.EARPIECE,
        ).filter { it in detected }
        _availableAudioRoutes.value = ordered
    }

    fun selectAudioRoute(route: AudioRouteOption) {
        val am = audioManager ?: return
        hasUserChangedRoute = true
        applyAudioRoute(am, route)
    }

    private fun applyAudioRoute(am: AudioManager, route: AudioRouteOption) {
        _activeAudioRoute.value = route
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val commDevices = am.availableCommunicationDevices
                val target = when (route) {
                    AudioRouteOption.BLUETOOTH -> commDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                            it.type == AudioDeviceInfo.TYPE_HEARING_AID
                    }
                    AudioRouteOption.WIRED_HEADSET -> commDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                            it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                    }
                    AudioRouteOption.SPEAKER -> commDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    AudioRouteOption.EARPIECE -> commDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                    }
                }
                if (target != null && am.setCommunicationDevice(target)) {
                    return
                }
            }

            @Suppress("DEPRECATION")
            when (route) {
                AudioRouteOption.BLUETOOTH -> {
                    am.isSpeakerphoneOn = false
                    if (hasBluetoothConnectPermission()) {
                        am.startBluetoothSco()
                        am.isBluetoothScoOn = true
                    }
                }
                AudioRouteOption.WIRED_HEADSET -> {
                    am.isBluetoothScoOn = false
                    if (hasBluetoothConnectPermission()) {
                        am.stopBluetoothSco()
                    }
                    am.isSpeakerphoneOn = false
                }
                AudioRouteOption.SPEAKER -> {
                    am.isBluetoothScoOn = false
                    if (hasBluetoothConnectPermission()) {
                        am.stopBluetoothSco()
                    }
                    am.isSpeakerphoneOn = true
                }
                AudioRouteOption.EARPIECE -> {
                    am.isBluetoothScoOn = false
                    if (hasBluetoothConnectPermission()) {
                        am.stopBluetoothSco()
                    }
                    am.isSpeakerphoneOn = false
                }
            }
        } catch (t: Throwable) {
            Log.w(MEDIA_TAG, "Failed to switch audio route to $route", t)
        }
    }

    fun setSpeakerphone(enabled: Boolean) {
        selectAudioRoute(if (enabled) AudioRouteOption.SPEAKER else AudioRouteOption.EARPIECE)
    }

    fun startRingbackTone() {
        if (ringbackJob?.isActive == true) return
        ringbackJob = audioScope.launch {
            val gen = runCatching { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 55) }.getOrNull()
                ?: return@launch
            synchronized(toneLock) {
                ringbackToneGenerator = gen
            }
            try {
                while (isActive) {
                    runCatching { gen.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1400) }
                    delay(3500L)
                }
            } finally {
                synchronized(toneLock) {
                    runCatching { gen.stopTone() }
                    runCatching { gen.release() }
                    if (ringbackToneGenerator === gen) {
                        ringbackToneGenerator = null
                    }
                }
            }
        }
    }

    fun stopRingbackTone() {
        ringbackJob?.cancel()
        ringbackJob = null
        synchronized(toneLock) {
            runCatching { ringbackToneGenerator?.stopTone() }
            runCatching { ringbackToneGenerator?.release() }
            ringbackToneGenerator = null
        }
    }

    fun startIncomingRingtone() {
        IncomingRingtoneCoordinator.register(this)
        if (ringtone?.isPlaying == true || ringtonePlayer?.isPlaying == true) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val systemUri = runCatching {
            RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        }.getOrNull()
        val systemIsSilent = systemUri == null ||
            systemUri == Uri.EMPTY ||
            systemUri.toString().contains("silent", ignoreCase = true)

        val playedSystem = if (!systemIsSilent) {
            runCatching {
                val r = RingtoneManager.getRingtone(context, systemUri) ?: return@runCatching false
                r.audioAttributes = attrs
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    r.isLooping = true
                }
                r.play()
                ringtone = r
                true
            }.getOrDefault(false)
        } else {
            false
        }

        if (!playedSystem) {
            runCatching {
                val player = MediaPlayer().apply {
                    setAudioAttributes(attrs)
                    val ringUri = Uri.parse("android.resource://${context.packageName}/${R.raw.faizo_call_ring}")
                    setDataSource(context, ringUri)
                    isLooping = true
                    prepare()
                    start()
                }
                ringtonePlayer = player
            }.onFailure { e ->
                Log.w(MEDIA_TAG, "Unable to start fallback incoming ringtone", e)
            }
        }
    }

    fun stopRingtone() {
        IncomingRingtoneCoordinator.unregister(this)
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { ringtonePlayer?.stop() }
        runCatching { ringtonePlayer?.release() }
        ringtonePlayer = null
    }

    fun stopAudioSession() {
        stopRingtone()
        stopRingbackTone()
        if (!activeSession) return
        activeSession = false
        hasUserChangedRoute = false
        audioManager?.let { am ->
            unregisterDeviceListeners(am)
            abandonCallAudioFocus(am)
            try {
                @Suppress("DEPRECATION")
                runCatching {
                    am.isBluetoothScoOn = false
                    am.stopBluetoothSco()
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    am.clearCommunicationDevice()
                }
                @Suppress("DEPRECATION")
                am.isSpeakerphoneOn = previousSpeaker
                am.mode = previousMode
            } catch (_: Exception) {
            }
        }
        _activeAudioRoute.value = AudioRouteOption.EARPIECE
    }

    private fun registerDeviceListeners(am: AudioManager) {
        if (!callbackRegistered) {
            runCatching {
                am.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
                callbackRegistered = true
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !commListenerRegistered) {
            val listener = commDeviceListener as? AudioManager.OnCommunicationDeviceChangedListener
            if (listener != null) {
                runCatching {
                    am.addOnCommunicationDeviceChangedListener(context.mainExecutor, listener)
                    commListenerRegistered = true
                }
            }
        }
    }

    private fun unregisterDeviceListeners(am: AudioManager) {
        if (callbackRegistered) {
            runCatching { am.unregisterAudioDeviceCallback(deviceCallback) }
            callbackRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && commListenerRegistered) {
            val listener = commDeviceListener as? AudioManager.OnCommunicationDeviceChangedListener
            if (listener != null) {
                runCatching { am.removeOnCommunicationDeviceChangedListener(listener) }
            }
            commListenerRegistered = false
        }
    }

    private fun refreshRoutesAndAutoSwitchIfPreferred() {
        val before = _availableAudioRoutes.value
        refreshAvailableRoutes()
        val after = _availableAudioRoutes.value
        if (!activeSession) return
        if (AudioRouteOption.BLUETOOTH in after &&
            AudioRouteOption.BLUETOOTH !in before &&
            hasBluetoothConnectPermission()
        ) {
            selectAudioRoute(AudioRouteOption.BLUETOOTH)
        } else if (AudioRouteOption.WIRED_HEADSET in after && AudioRouteOption.WIRED_HEADSET !in before) {
            selectAudioRoute(AudioRouteOption.WIRED_HEADSET)
        } else if (_activeAudioRoute.value !in after) {
            selectAudioRoute(AudioRouteOption.EARPIECE)
        }
    }

    private fun mapDeviceInfoToRoute(info: AudioDeviceInfo?): AudioRouteOption? {
        if (info == null) return null
        return when (info.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_HEARING_AID -> AudioRouteOption.BLUETOOTH

            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET -> AudioRouteOption.WIRED_HEADSET

            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> AudioRouteOption.SPEAKER
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> AudioRouteOption.EARPIECE
            else -> null
        }
    }
}

data class SelectedFileMeta(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationSec: Long? = null,
)

object ChatFileMetadataReader {
    fun readMeta(context: Context, uri: Uri, isVideo: Boolean = false): SelectedFileMeta {
        val resolver = context.applicationContext.contentResolver
        var displayName = if (isVideo) "video_${System.currentTimeMillis()}.mp4" else "document_${System.currentTimeMillis()}.pdf"
        var sizeBytes = 0L
        if (uri.scheme == "file" && !uri.path.isNullOrBlank()) {
            val file = File(uri.path!!)
            if (file.exists()) {
                val rawName = file.name.substringAfter("__", file.name).trim()
                if (rawName.isNotBlank()) displayName = rawName.take(140)
                sizeBytes = file.length().coerceAtLeast(0L)
            }
        } else {
            runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            val rawName = cursor.getString(nameIdx)?.trim()
                            if (!rawName.isNullOrBlank()) displayName = rawName.take(140)
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            }
        }
        val inferredExtMime = uri.path?.substringAfterLast('.', "")
            ?.lowercase()
            ?.takeIf { it.isNotBlank() }
            ?.let { MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
        val mimeType = resolver.getType(uri)?.takeIf { it.isNotBlank() }
            ?: inferredExtMime
            ?: if (isVideo) "video/mp4" else "application/pdf"
        var durationSec: Long? = null
        if (isVideo) {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context.applicationContext, uri)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                if (durationMs != null && durationMs > 0L) {
                    durationSec = (durationMs / 1000L).coerceIn(1L, 86400L)
                }
            }
            runCatching { retriever.release() }
        }
        return SelectedFileMeta(
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            durationSec = durationSec,
        )
    }

    fun formatFileSize(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> "${(safe / 1024.0).let { String.format("%.1f", it) }} KB"
            else -> "${(safe / (1024.0 * 1024.0)).let { String.format("%.1f", it) }} MB"
        }
    }
}
