package com.example.data.nearby

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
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
import android.os.Looper
import android.provider.OpenableColumns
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
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import android.os.ParcelFileDescriptor
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.coroutines.resume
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
    val latitude: Double? = null,
    val longitude: Double? = null,
    val hopCount: Int = 0,
    val imageBytes: ByteArray? = null,
    val localFilePath: String? = null,
    val fileName: String? = null,
    val mimeType: String? = null,
    val fileSizeBytes: Long? = null,
    val isFileDrop: Boolean = false,
) {
    fun hasLocation(): Boolean = NearbyMeshPacket.isValidCoordinates(latitude, longitude)
    fun hasFile(): Boolean = isFileDrop && !localFilePath.isNullOrBlank()
}

private data class IncomingFileDropMeta(
    val payloadId: Long,
    val msgId: String,
    val senderName: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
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

    private val _activeFileTransferLabel = MutableStateFlow<String?>(null)
    val activeFileTransferLabel: StateFlow<String?> = _activeFileTransferLabel.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _cachedGpsCoords = MutableStateFlow<Pair<Double, Double>?>(null)
    val cachedGpsCoords: StateFlow<Pair<Double, Double>?> = _cachedGpsCoords.asStateFlow()

    private var localAdvertisingName: String = "FaizoWorld Peer"
    private var pttJob: Job? = null
    private val pttOutputStreams = CopyOnWriteArrayList<PipedOutputStream>()
    private var torchJob: Job? = null
    private val activeAudioStreamJobs = ConcurrentHashMap<Long, Job>()
    private val incomingFileMetaMap = ConcurrentHashMap<Long, IncomingFileDropMeta>()
    private val incomingFilePayloads = ConcurrentHashMap<Long, Payload>()
    private val completedFilePayloadIds = ConcurrentHashMap.newKeySet<Long>()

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

                Payload.Type.FILE -> {
                    incomingFilePayloads[payload.id] = payload
                    if (completedFilePayloadIds.contains(payload.id)) {
                        tryFinalizeIncomingFile(payload.id)
                    }
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            when (update.status) {
                PayloadTransferUpdate.Status.IN_PROGRESS -> {
                    if (incomingFilePayloads.containsKey(update.payloadId) ||
                        incomingFileMetaMap.containsKey(update.payloadId)
                    ) {
                        val metaName = incomingFileMetaMap[update.payloadId]?.fileName
                        val pct = if (update.totalBytes > 0L) {
                            ((update.bytesTransferred * 100L) / update.totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            null
                        }
                        _activeFileTransferLabel.value = buildString {
                            append(metaName ?: "File")
                            if (pct != null) append(" ($pct%)")
                        }
                    }
                }

                PayloadTransferUpdate.Status.SUCCESS -> {
                    completedFilePayloadIds.add(update.payloadId)
                    if (incomingFilePayloads.containsKey(update.payloadId)) {
                        tryFinalizeIncomingFile(update.payloadId)
                    }
                    if (incomingFilePayloads.isEmpty()) {
                        _activeFileTransferLabel.value = null
                    }
                }

                PayloadTransferUpdate.Status.FAILURE,
                PayloadTransferUpdate.Status.CANCELED -> {
                    activeAudioStreamJobs.remove(update.payloadId)?.cancel()
                    if (activeAudioStreamJobs.isEmpty()) {
                        _incomingVoiceSpeaker.value = null
                    }
                    incomingFilePayloads.remove(update.payloadId)
                    incomingFileMetaMap.remove(update.payloadId)
                    completedFilePayloadIds.remove(update.payloadId)
                    _activeFileTransferLabel.value = null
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
        incomingFileMetaMap.clear()
        incomingFilePayloads.clear()
        completedFilePayloadIds.clear()
        _activeFileTransferLabel.value = null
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

    fun refreshOfflineGpsPreview() {
        if (!hasLocationPermission(appContext)) return
        scope.launch {
            val coords = resolveOfflineGpsLocation(timeoutMs = 2_500L)
            if (coords != null) {
                _cachedGpsCoords.value = coords
            }
        }
    }

    fun sendSosBeacon(
        senderUid: String,
        senderName: String,
        note: String,
        includeGpsLocation: Boolean = true,
    ) {
        scope.launch {
            val coords = if (includeGpsLocation && hasLocationPermission(appContext)) {
                resolveOfflineGpsLocation(timeoutMs = 1_500L) ?: _cachedGpsCoords.value
            } else {
                null
            }
            if (coords != null) {
                _cachedGpsCoords.value = coords
            }
            val battery = readBatteryPercent()
            val body = note.trim().ifBlank { "SOS! Need immediate assistance." }
            val packet = NearbyMeshPacket(
                type = MeshPacketType.SOS,
                senderUid = senderUid,
                senderName = senderName.ifBlank { localAdvertisingName },
                text = body,
                batteryPercent = battery,
                latitude = coords?.first,
                longitude = coords?.second,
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
                    latitude = packet.latitude,
                    longitude = packet.longitude,
                    hopCount = 0,
                )
            )
            broadcastBytesToConnected(packet.encode(), excludeEndpointId = null)
        }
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

    fun sendOfflineFile(senderUid: String, senderName: String, uri: Uri) {
        val targets = connectedEndpointIds()
        if (targets.isEmpty()) {
            _statusMessage.value = "Connect to at least one nearby peer first."
            return
        }
        scope.launch(Dispatchers.IO) {
            val (rawName, _) = queryUriDisplayNameAndSize(uri)
            val safeFileName = sanitizeFileName(rawName ?: "shared_file.bin")
            val mimeType = (appContext.contentResolver.getType(uri) ?: "application/octet-stream")
                .replace("|", "/")
            val cleanSender = senderName.trim().take(32).replace("|", " ").ifBlank { localAdvertisingName }
            val msgId = UUID.randomUUID().toString().replace("-", "").take(16)

            val dropsDir = File(appContext.filesDir, "nearby_drops").apply { mkdirs() }
            val localCopyFile = File(dropsDir, "${msgId}_$safeFileName")
            val copySuccess = runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(localCopyFile).use { output ->
                        input.copyTo(output)
                    }
                } != null
            }.getOrDefault(false)

            if (!copySuccess || !localCopyFile.exists()) {
                _statusMessage.value = "Could not read selected file."
                return@launch
            }

            val sizeBytes = localCopyFile.length()
            _activeFileTransferLabel.value = safeFileName
            val filePayload = runCatching { Payload.fromFile(localCopyFile) }.getOrNull()
            if (filePayload == null) {
                _activeFileTransferLabel.value = null
                _statusMessage.value = "Could not prepare offline file payload."
                return@launch
            }

            val metaHeader = "$FILE_META_MAGIC|${filePayload.id}|$msgId|$cleanSender|$safeFileName|$mimeType|$sizeBytes"
            broadcastBytesToConnected(metaHeader.toByteArray(Charsets.UTF_8), excludeEndpointId = null)
            connectionsClient.sendPayload(targets, filePayload)

            appendMessage(
                OfflineMeshMessage(
                    id = msgId,
                    senderUid = senderUid,
                    senderName = cleanSender,
                    text = safeFileName,
                    timestampMs = System.currentTimeMillis(),
                    isMine = true,
                    localFilePath = localCopyFile.absolutePath,
                    fileName = safeFileName,
                    mimeType = mimeType,
                    fileSizeBytes = sizeBytes,
                    isFileDrop = true,
                )
            )
            _activeFileTransferLabel.value = null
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
        pttOutputStreams.clear()
        pttOutputStreams.addAll(outStreams)
        _isTalkingPtt.value = true

        pttJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(minBuf)
            try {
                recorder.startRecording()
                while (isActive && _isTalkingPtt.value) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        pttOutputStreams.forEach { stream ->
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
        val snapshot = pttOutputStreams.toList()
        pttOutputStreams.clear()
        snapshot.forEach { runCatching { it.close() } }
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
        if (bytes.size > FILE_META_MAGIC.length + 4 &&
            bytes.copyOfRange(0, FILE_META_MAGIC.length).toString(Charsets.UTF_8) == FILE_META_MAGIC
        ) {
            parseIncomingFileMeta(bytes)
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
            latitude = packet.latitude,
            longitude = packet.longitude,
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

    private fun parseIncomingFileMeta(bytes: ByteArray) {
        // Format: FMETA|<payloadId>|<msgId>|<senderName>|<fileName>|<mimeType>|<sizeBytes>
        val raw = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull() ?: return
        val parts = raw.split("|")
        if (parts.size < 7 || parts[0] != FILE_META_MAGIC) return
        val payloadId = parts[1].toLongOrNull() ?: return
        val msgId = parts[2].ifBlank { UUID.randomUUID().toString() }
        val senderName = parts[3].ifBlank { "Nearby Peer" }
        val fileName = sanitizeFileName(parts[4].ifBlank { "received_file.bin" })
        val mimeType = parts[5].ifBlank { "application/octet-stream" }
        val sizeBytes = parts[6].toLongOrNull() ?: 0L

        incomingFileMetaMap[payloadId] = IncomingFileDropMeta(
            payloadId = payloadId,
            msgId = msgId,
            senderName = senderName,
            fileName = fileName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
        )
        if (completedFilePayloadIds.contains(payloadId) && incomingFilePayloads.containsKey(payloadId)) {
            tryFinalizeIncomingFile(payloadId)
        }
    }

    private fun tryFinalizeIncomingFile(payloadId: Long) {
        val payload = incomingFilePayloads[payloadId] ?: return
        val meta = incomingFileMetaMap[payloadId]
        val fileHandle = payload.asFile() ?: return

        incomingFilePayloads.remove(payloadId)
        incomingFileMetaMap.remove(payloadId)
        completedFilePayloadIds.remove(payloadId)

        val safeMsgId = meta?.msgId ?: "drop_${payloadId}"
        if (!deduplicator.markIfNew("file_$safeMsgId")) return

        val fileName = sanitizeFileName(meta?.fileName ?: "nearby_file_$payloadId")
        val mimeType = meta?.mimeType ?: "application/octet-stream"
        val senderName = meta?.senderName ?: "Nearby Peer"

        scope.launch(Dispatchers.IO) {
            val dropsDir = File(appContext.filesDir, "nearby_drops").apply { mkdirs() }
            val destFile = File(dropsDir, "${safeMsgId}_$fileName")
            val copied = runCatching {
                val javaFile = fileHandle.asJavaFile()
                if (javaFile != null && javaFile.exists()) {
                    javaFile.inputStream().use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                    runCatching { javaFile.delete() }
                    true
                } else {
                    val pfd = fileHandle.asParcelFileDescriptor() ?: return@runCatching false
                    ParcelFileDescriptor.AutoCloseInputStream(pfd).use { input ->
                        FileOutputStream(destFile).use { output -> input.copyTo(output) }
                    }
                    true
                }
            }.getOrDefault(false)

            if (copied && destFile.exists()) {
                val actualSize = destFile.length().takeIf { it > 0L } ?: (meta?.sizeBytes ?: 0L)
                appendMessage(
                    OfflineMeshMessage(
                        id = safeMsgId,
                        senderUid = senderName,
                        senderName = senderName,
                        text = fileName,
                        timestampMs = System.currentTimeMillis(),
                        isMine = false,
                        localFilePath = destFile.absolutePath,
                        fileName = fileName,
                        mimeType = mimeType,
                        fileSizeBytes = actualSize,
                        isFileDrop = true,
                    )
                )
            }
            if (incomingFilePayloads.isEmpty()) {
                _activeFileTransferLabel.value = null
            }
        }
    }

    private fun queryUriDisplayNameAndSize(uri: Uri): Pair<String?, Long?> {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx) else null
                    name to size
                } else {
                    null to null
                }
            } ?: (null to null)
        }.getOrDefault(null to null)
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace("|", "_")
            .replace("/", "_")
            .replace("\\", "_")
            .replace("..", "_")
        return cleaned.take(80).ifBlank { "nearby_file.bin" }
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

    @SuppressLint("MissingPermission")
    private suspend fun resolveOfflineGpsLocation(timeoutMs: Long): Pair<Double, Double>? {
        if (!hasLocationPermission(appContext)) return null
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val lastKnown = readBestLastKnownLocation(lm)
        val isRecentEnough = lastKnown != null && (System.currentTimeMillis() - lastKnown.time) <= 90_000L
        if (isRecentEnough && lastKnown != null) {
            return lastKnown.latitude to lastKnown.longitude
        }

        val fresh = withTimeoutOrNull(timeoutMs) {
            requestSingleOfflineGpsFix(lm)
        }
        val best = fresh ?: lastKnown ?: return null
        return if (NearbyMeshPacket.isValidCoordinates(best.latitude, best.longitude)) {
            best.latitude to best.longitude
        } else {
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun readBestLastKnownLocation(lm: LocationManager): Location? {
        val providers = buildList {
            add(LocationManager.GPS_PROVIDER)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
        }
        return providers.mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleOfflineGpsFix(lm: LocationManager): Location? {
        val activeProvider = when {
            runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false) ->
                LocationManager.GPS_PROVIDER
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { lm.isProviderEnabled(LocationManager.FUSED_PROVIDER) }.getOrDefault(false) ->
                LocationManager.FUSED_PROVIDER
            runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false) ->
                LocationManager.NETWORK_PROVIDER
            else -> return null
        }

        return withContext(Dispatchers.Main.immediate) {
            suspendCancellableCoroutine { cont ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val cancelSignal = android.os.CancellationSignal()
                    cont.invokeOnCancellation { cancelSignal.cancel() }
                    runCatching {
                        lm.getCurrentLocation(
                            activeProvider,
                            cancelSignal,
                            ContextCompat.getMainExecutor(appContext),
                        ) { loc ->
                            if (cont.isActive) cont.resume(loc)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                } else {
                    val listener = object : LocationListener {
                        override fun onLocationChanged(location: Location) {
                            runCatching { lm.removeUpdates(this) }
                            if (cont.isActive) cont.resume(location)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
                    }
                    cont.invokeOnCancellation {
                        runCatching { lm.removeUpdates(listener) }
                    }
                    runCatching {
                        lm.requestLocationUpdates(
                            activeProvider,
                            0L,
                            0f,
                            listener,
                            Looper.getMainLooper(),
                        )
                    }.onFailure {
                        if (cont.isActive) cont.resume(null)
                    }
                }
            }
        }
    }

    private fun compressUriToCompactJpeg(uri: Uri): ByteArray? {
        return runCatching {
            val raw = appContext.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            try {
                val maxTargets = intArrayOf(640, 480, 360, 260)
                val qualities = intArrayOf(68, 52, 38, 26)
                var bestBytes: ByteArray? = null
                for (dimLimit in maxTargets) {
                    val maxDim = max(raw.width, raw.height).coerceAtLeast(1)
                    val scaled = if (maxDim > dimLimit) {
                        val ratio = dimLimit.toFloat() / maxDim.toFloat()
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * ratio).toInt().coerceAtLeast(1),
                            (raw.height * ratio).toInt().coerceAtLeast(1),
                            true,
                        )
                    } else {
                        raw
                    }
                    try {
                        for (quality in qualities) {
                            val out = ByteArrayOutputStream()
                            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                            val candidate = out.toByteArray()
                            bestBytes = candidate
                            if (candidate.size <= MAX_NEARBY_PHOTO_BYTES) {
                                return candidate
                            }
                        }
                    } finally {
                        if (scaled !== raw) {
                            scaled.recycle()
                        }
                    }
                }
                bestBytes?.takeIf { it.size <= MAX_NEARBY_BYTES_PAYLOAD }
            } finally {
                raw.recycle()
            }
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
        private const val FILE_META_MAGIC = "FMETA"
        private const val WALKIE_SAMPLE_RATE = 16000
        private const val MAX_NEARBY_PHOTO_BYTES = 28_000
        private const val MAX_NEARBY_BYTES_PAYLOAD = 32_000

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

        fun locationPermissions(): Array<String> = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )

        fun hasLocationPermission(context: Context): Boolean {
            val fine = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            val coarse = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
            return fine || coarse
        }
    }
}
