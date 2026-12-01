package com.example.data.nearby

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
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
import java.io.ByteArrayOutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

data class NearbyPeer(
    val endpointId: String,
    val endpointName: String,
    val isConnected: Boolean,
)

data class OfflineMeshMessage(
    val id: String,
    val senderUid: String,
    val senderName: String,
    val text: String,
    val timestampMs: Long,
    val isMine: Boolean,
    val isSos: Boolean = false,
    val batteryPercent: Int? = null,
    val hopCount: Int = 0,
    val imageBytes: ByteArray? = null,
)

class NearbyWalkieMeshManager(context: Context) {
    private val appContext = context.applicationContext
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val deduplicator = MeshPacketDeduplicator()
    private val peerMap = ConcurrentHashMap<String, NearbyPeer>()

    private val _isMeshActive = MutableStateFlow(false)
    val isMeshActive: StateFlow<Boolean> = _isMeshActive.asStateFlow()

    private val _peers = MutableStateFlow<List<NearbyPeer>>(emptyList())
    val peers: StateFlow<List<NearbyPeer>> = _peers.asStateFlow()

    private val _messages = MutableStateFlow<List<OfflineMeshMessage>>(emptyList())
    val messages: StateFlow<List<OfflineMeshMessage>> = _messages.asStateFlow()

    private val _activeSosAlert = MutableStateFlow<OfflineMeshMessage?>(null)
    val activeSosAlert: StateFlow<OfflineMeshMessage?> = _activeSosAlert.asStateFlow()

    private val _isTalkingPtt = MutableStateFlow(false)
    val isTalkingPtt: StateFlow<Boolean> = _isTalkingPtt.asStateFlow()

    private val _incomingVoiceSpeaker = MutableStateFlow<String?>(null)
    val incomingVoiceSpeaker: StateFlow<String?> = _incomingVoiceSpeaker.asStateFlow()

    private val _isTorchStrobeActive = MutableStateFlow(false)
    val isTorchStrobeActive: StateFlow<Boolean> = _isTorchStrobeActive.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private var localAdvertisingName: String = "FaizoWorld Peer"
    private var pttJob: Job? = null
    private var pttOutputStreams = mutableListOf<PipedOutputStream>()
    private var torchJob: Job? = null
    private val activeAudioStreamJobs = ConcurrentHashMap<Long, Job>()

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val bytes = payload.asBytes() ?: return
                    handleIncomingBytes(endpointId, bytes)
                }

                Payload.Type.STREAM -> {
                    val stream = payload.asStream()?.asInputStream() ?: return
                    val speakerName = peerMap[endpointId]?.endpointName ?: "Nearby Peer"
                    val job = scope.launch(Dispatchers.IO) {
                        _incomingVoiceSpeaker.value = speakerName
                        playIncomingPcmStream(stream)
                        _incomingVoiceSpeaker.value = null
                        activeAudioStreamJobs.remove(payload.id)
                    }
                    activeAudioStreamJobs[payload.id] = job
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            if (update.status == PayloadTransferUpdate.Status.FAILURE ||
                update.status == PayloadTransferUpdate.Status.CANCELED
            ) {
                activeAudioStreamJobs.remove(update.payloadId)?.cancel()
                if (activeAudioStreamJobs.isEmpty()) {
                    _incomingVoiceSpeaker.value = null
                }
            }
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            peerMap[endpointId] = NearbyPeer(
                endpointId = endpointId,
                endpointName = info.endpointName,
                isConnected = false,
            )
            publishPeers()
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            when (resolution.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    val existing = peerMap[endpointId]
                    peerMap[endpointId] = NearbyPeer(
                        endpointId = endpointId,
                        endpointName = existing?.endpointName ?: endpointId,
                        isConnected = true,
                    )
                }

                else -> {
                    val existing = peerMap[endpointId]
                    if (existing != null) {
                        peerMap[endpointId] = existing.copy(isConnected = false)
                    }
                }
            }
            publishPeers()
        }

        override fun onDisconnected(endpointId: String) {
            peerMap.remove(endpointId)
            publishPeers()
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            if (peerMap[endpointId]?.isConnected == true) return
            peerMap[endpointId] = NearbyPeer(
                endpointId = endpointId,
                endpointName = info.endpointName,
                isConnected = false,
            )
            publishPeers()
            connectionsClient.requestConnection(
                localAdvertisingName,
                endpointId,
                connectionLifecycleCallback,
            )
        }

        override fun onEndpointLost(endpointId: String) {
            if (peerMap[endpointId]?.isConnected != true) {
                peerMap.remove(endpointId)
                publishPeers()
            }
        }
    }

    fun startMesh(userDisplayName: String) {
        if (_isMeshActive.value) return
        if (!hasNearbyPermissions(appContext)) {
            _statusMessage.value = "Nearby/Bluetooth permission required."
            return
        }
        localAdvertisingName = userDisplayName.trim().take(28).ifBlank { "FaizoWorld User" }
        _statusMessage.value = null
        _isMeshActive.value = true

        val advOptions = AdvertisingOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        connectionsClient.startAdvertising(
            localAdvertisingName,
            SERVICE_ID,
            connectionLifecycleCallback,
            advOptions,
        ).addOnFailureListener { err ->
            _statusMessage.value = err.localizedMessage
        }

        val discOptions = DiscoveryOptions.Builder()
            .setStrategy(Strategy.P2P_CLUSTER)
            .build()
        connectionsClient.startDiscovery(
            SERVICE_ID,
            endpointDiscoveryCallback,
            discOptions,
        ).addOnFailureListener { err ->
            _statusMessage.value = err.localizedMessage
        }
    }

    fun stopMesh() {
        stopPushToTalk()
        stopTorchStrobe()
        runCatching { connectionsClient.stopAdvertising() }
        runCatching { connectionsClient.stopDiscovery() }
        runCatching { connectionsClient.stopAllEndpoints() }
        activeAudioStreamJobs.values.forEach { it.cancel() }
        activeAudioStreamJobs.clear()
        peerMap.clear()
        publishPeers()
        _incomingVoiceSpeaker.value = null
        _isMeshActive.value = false
    }

    fun sendTextMessage(senderUid: String, senderName: String, rawText: String) {
        val clean = rawText.trim().take(800)
        if (clean.isBlank()) return
        val packet = NearbyMeshPacket(
            type = MeshPacketType.CHAT,
            senderUid = senderUid,
            senderName = senderName.ifBlank { localAdvertisingName },
            text = clean,
        )
        deduplicator.markIfNew(packet.packetId)
        appendMessage(
            OfflineMeshMessage(
                id = packet.packetId,
                senderUid = packet.senderUid,
                senderName = packet.senderName,
                text = packet.text,
                timestampMs = packet.timestampMs,
                isMine = true,
                hopCount = 0,
            )
        )
        broadcastBytesToConnected(packet.encode(), excludeEndpointId = null)
    }

    fun sendSosBeacon(senderUid: String, senderName: String, note: String) {
        val battery = readBatteryPercent()
        val body = note.trim().ifBlank { "SOS! Need immediate assistance." }
        val packet = NearbyMeshPacket(
            type = MeshPacketType.SOS,
            senderUid = senderUid,
            senderName = senderName.ifBlank { localAdvertisingName },
            text = body,
            batteryPercent = battery,
        )
        deduplicator.markIfNew(packet.packetId)
        appendMessage(
            OfflineMeshMessage(
                id = packet.packetId,
                senderUid = packet.senderUid,
                senderName = packet.senderName,
                text = packet.text,
                timestampMs = packet.timestampMs,
                isMine = true,
                isSos = true,
                batteryPercent = battery,
                hopCount = 0,
            )
        )
        broadcastBytesToConnected(packet.encode(), excludeEndpointId = null)
    }

    fun sendPhoto(senderUid: String, senderName: String, uri: Uri) {
        scope.launch(Dispatchers.IO) {
            val imageBytes = compressUriToCompactJpeg(uri) ?: return@launch
            val cleanName = senderName.trim().take(32).replace("|", " ").ifBlank { localAdvertisingName }
            val msgId = UUID.randomUUID().toString().replace("-", "").take(16)
            val header = "$PHOTO_MAGIC|$msgId|$cleanName|".toByteArray(Charsets.UTF_8)
            val wirePayload = ByteArray(header.size + imageBytes.size)
            System.arraycopy(header, 0, wirePayload, 0, header.size)
            System.arraycopy(imageBytes, 0, wirePayload, header.size, imageBytes.size)

            appendMessage(
                OfflineMeshMessage(
                    id = msgId,
                    senderUid = senderUid,
                    senderName = cleanName,
                    text = "📷 Photo",
                    timestampMs = System.currentTimeMillis(),
                    isMine = true,
                    imageBytes = imageBytes,
                )
            )
            broadcastBytesToConnected(wirePayload, excludeEndpointId = null)
        }
    }

    @SuppressLint("MissingPermission")
    fun startPushToTalk() {
        if (_isTalkingPtt.value) return
        val connectedIds = connectedEndpointIds()
        if (connectedIds.isEmpty()) {
            _statusMessage.value = "Connect to at least one nearby peer first."
            return
        }
        if (ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            _statusMessage.value = "Microphone permission is required for Walkie-Talkie."
            return
        }

        val sampleRate = WALKIE_SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        }.getOrNull()

        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder?.release()
            _statusMessage.value = "Could not open microphone."
            return
        }

        val outStreams = mutableListOf<PipedOutputStream>()
        connectedIds.forEach { epId ->
            runCatching {
                val pipeIn = PipedInputStream(16384)
                val pipeOut = PipedOutputStream(pipeIn)
                outStreams.add(pipeOut)
                connectionsClient.sendPayload(epId, Payload.fromStream(pipeIn))
            }
        }
        if (outStreams.isEmpty()) {
            recorder.release()
            return
        }
        pttOutputStreams = outStreams
        _isTalkingPtt.value = true

        pttJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(minBuf)
            try {
                recorder.startRecording()
                while (isActive && _isTalkingPtt.value) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        outStreams.forEach { stream ->
                            runCatching {
                                stream.write(buffer, 0, read)
                                stream.flush()
                            }
                        }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                outStreams.forEach { runCatching { it.close() } }
            }
        }
    }

    fun stopPushToTalk() {
        _isTalkingPtt.value = false
        pttJob?.cancel()
        pttJob = null
        pttOutputStreams.forEach { runCatching { it.close() } }
        pttOutputStreams.clear()
    }

    fun toggleTorchStrobe() {
        if (_isTorchStrobeActive.value) {
            stopTorchStrobe()
        } else {
            startTorchStrobe()
        }
    }

    private fun startTorchStrobe() {
        val cm = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return
        val cameraId = runCatching {
            cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return

        _isTorchStrobeActive.value = true
        torchJob = scope.launch(Dispatchers.IO) {
            try {
                var on = false
                while (isActive && _isTorchStrobeActive.value) {
                    on = !on
                    runCatching { cm.setTorchMode(cameraId, on) }
                    delay(260L)
                }
            } finally {
                runCatching { cm.setTorchMode(cameraId, false) }
                _isTorchStrobeActive.value = false
            }
        }
    }

    private fun stopTorchStrobe() {
        _isTorchStrobeActive.value = false
        torchJob?.cancel()
        torchJob = null
    }

    fun dismissSosAlert() {
        _activeSosAlert.value = null
    }

    fun dispose() {
        stopMesh()
        scope.cancel()
    }

    private fun handleIncomingBytes(senderEndpointId: String, bytes: ByteArray) {
        if (bytes.size > PHOTO_MAGIC.length + 4 &&
            bytes.copyOfRange(0, PHOTO_MAGIC.length).toString(Charsets.UTF_8) == PHOTO_MAGIC
        ) {
            parseIncomingPhoto(bytes)
            return
        }

        val packet = NearbyMeshPacket.decode(bytes) ?: return
        if (!deduplicator.markIfNew(packet.packetId)) return

        val msg = OfflineMeshMessage(
            id = packet.packetId,
            senderUid = packet.senderUid,
            senderName = packet.senderName,
            text = packet.text,
            timestampMs = packet.timestampMs,
            isMine = false,
            isSos = packet.type == MeshPacketType.SOS,
            batteryPercent = packet.batteryPercent,
            hopCount = packet.hopCount,
        )
        appendMessage(msg)

        if (packet.type == MeshPacketType.SOS) {
            _activeSosAlert.value = msg
            playSosAlertTone()
        }

        // Multi-hop mesh forwarding to all other connected peers
        val relayed = packet.nextHopPacket()
        if (relayed != null) {
            broadcastBytesToConnected(relayed.encode(), excludeEndpointId = senderEndpointId)
        }
    }

    private fun parseIncomingPhoto(bytes: ByteArray) {
        // Format: IMG1|<id>|<senderName>|<jpegBytes>
        var pipeCount = 0
        var thirdPipeIdx = -1
        for (i in bytes.indices) {
            if (bytes[i] == '|'.code.toByte()) {
                pipeCount++
                if (pipeCount == 3) {
                    thirdPipeIdx = i
                    break
                }
            }
        }
        if (thirdPipeIdx <= 0 || thirdPipeIdx >= bytes.lastIndex) return
        val header = runCatching {
            bytes.copyOfRange(0, thirdPipeIdx).toString(Charsets.UTF_8)
        }.getOrNull() ?: return
        val parts = header.split("|")
        if (parts.size < 3 || parts[0] != PHOTO_MAGIC) return
        val msgId = parts[1].ifBlank { UUID.randomUUID().toString() }
        if (!deduplicator.markIfNew("photo_$msgId")) return
        val senderName = parts[2].ifBlank { "Nearby Peer" }
        val imgBytes = bytes.copyOfRange(thirdPipeIdx + 1, bytes.size)
        appendMessage(
            OfflineMeshMessage(
                id = msgId,
                senderUid = senderName,
                senderName = senderName,
                text = "📷 Photo",
                timestampMs = System.currentTimeMillis(),
                isMine = false,
                imageBytes = imgBytes,
            )
        )
    }

    private fun broadcastBytesToConnected(bytes: ByteArray, excludeEndpointId: String?) {
        val targets = connectedEndpointIds().filter { it != excludeEndpointId }
        if (targets.isEmpty()) return
        val payload = Payload.fromBytes(bytes)
        connectionsClient.sendPayload(targets, payload)
    }

    private fun playIncomingPcmStream(inputStream: java.io.InputStream) {
        val minBuf = AudioTrack.getMinBufferSize(
            WALKIE_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)

        val audioTrack = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(WALKIE_SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        }.getOrNull() ?: return

        val buf = ByteArray(minBuf)
        try {
            audioTrack.play()
            while (true) {
                val read = runCatching { inputStream.read(buf) }.getOrElse { -1 }
                if (read <= 0) break
                audioTrack.write(buf, 0, read)
            }
        } finally {
            runCatching { audioTrack.stop() }
            runCatching { audioTrack.release() }
            runCatching { inputStream.close() }
        }
    }

    private fun playSosAlertTone() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                val tone = ToneGenerator(AudioManager.STREAM_ALARM, 90)
                tone.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 900)
                delay(1000L)
                tone.release()
            }
        }
    }

    private fun readBatteryPercent(): Int? {
        val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager ?: return null
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        return pct.takeIf { it in 0..100 }
    }

    private fun compressUriToCompactJpeg(uri: Uri): ByteArray? {
        return runCatching {
            val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            val maxDim = max(raw.width, raw.height).coerceAtLeast(1)
            val scaled = if (maxDim > 720) {
                val ratio = 720f / maxDim.toFloat()
                Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * ratio).toInt().coerceAtLeast(1),
                    (raw.height * ratio).toInt().coerceAtLeast(1),
                    true,
                )
            } else {
                raw
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
            out.toByteArray()
        }.getOrNull()
    }

    private fun appendMessage(message: OfflineMeshMessage) {
        _messages.value = (_messages.value + message).takeLast(120)
    }

    private fun connectedEndpointIds(): List<String> =
        peerMap.values.filter { it.isConnected }.map { it.endpointId }

    private fun publishPeers() {
        _peers.value = peerMap.values
            .sortedWith(compareByDescending<NearbyPeer> { it.isConnected }.thenBy { it.endpointName })
    }

    companion object {
        private const val SERVICE_ID = "com.aistudio.faizoworld.nearby"
        private const val PHOTO_MAGIC = "IMG1"
        private const val WALKIE_SAMPLE_RATE = 16000

        fun requiredRuntimePermissions(): Array<String> {
            return when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                    Manifest.permission.NEARBY_WIFI_DEVICES,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.RECORD_AUDIO,
                )

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_ADVERTISE,
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.RECORD_AUDIO,
                )

                else -> arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.RECORD_AUDIO,
                )
            }
        }

        fun hasNearbyPermissions(context: Context): Boolean {
            return requiredRuntimePermissions().all { perm ->
                ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
            }
        }
    }
}
