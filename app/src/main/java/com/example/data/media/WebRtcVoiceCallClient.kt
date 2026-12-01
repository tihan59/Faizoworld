package com.example.data.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera1Enumerator
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraEnumerationAndroid
import org.webrtc.CameraEnumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs

private const val WEBRTC_TAG = "WebRtcVoiceCall"

class WebRtcVoiceCallClient(context: Context) {
    private val appContext = context.applicationContext
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FaizoWebRtcWorker").apply { isDaemon = true }
    }

    @Volatile
    private var isDisposed = false

    @Volatile
    private var isLocallyMuted = false

    private var eglBase: EglBase? = null
    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null
    private var peerConnection: PeerConnection? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null
    private var videoCapturer: CameraVideoCapturer? = null
    private var surfaceTextureHelper: SurfaceTextureHelper? = null
    private var videoSource: VideoSource? = null
    private var localVideoTrackInternal: VideoTrack? = null
    private var activeCaptureFormat: Triple<Int, Int, Int>? = null
    private var isCapturingVideo = false

    private var isRemoteDescriptionSet = false
    private var lastAppliedAnswerSdp: String? = null
    private var lastAppliedOfferSdp: String? = null
    private val pendingRemoteCandidates = mutableListOf<IceCandidate>()
    private val seenCandidateKeys = mutableSetOf<String>()

    private val _iceState = MutableStateFlow<PeerConnection.IceConnectionState?>(null)
    val iceState: StateFlow<PeerConnection.IceConnectionState?> = _iceState.asStateFlow()

    private val _callError = MutableStateFlow<String?>(null)
    val callError: StateFlow<String?> = _callError.asStateFlow()

    private val _eglBaseContextFlow = MutableStateFlow<EglBase.Context?>(null)
    val eglBaseContextFlow: StateFlow<EglBase.Context?> = _eglBaseContextFlow.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    val eglBaseContext: EglBase.Context?
        get() = _eglBaseContextFlow.value ?: eglBase?.eglBaseContext

    private fun runOnWorker(block: () -> Unit) {
        if (isDisposed || executor.isShutdown) return
        runCatching {
            executor.execute {
                if (isDisposed) return@execute
                block()
            }
        }
    }

    private fun ensurePeerConnection(
        isVideo: Boolean,
        onIceCandidate: (IceCandidate) -> Unit,
    ): PeerConnection? {
        if (isDisposed) return null
        peerConnection?.let { return it }

        return try {
            ensureFactoryInitialized(appContext)
            val currentEgl = if (isVideo) {
                EglBase.create().also {
                    eglBase = it
                    _eglBaseContextFlow.value = it.eglBaseContext
                }
            } else {
                null
            }

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

            val useHwAec = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
            val useHwNs = runCatching { NoiseSuppressor.isAvailable() }.getOrDefault(false)

            val adm = JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioAttributes(audioAttributes)
                .setUseHardwareAcousticEchoCanceler(useHwAec)
                .setUseHardwareNoiseSuppressor(useHwNs)
                .setAudioRecordErrorCallback(object : JavaAudioDeviceModule.AudioRecordErrorCallback {
                    override fun onWebRtcAudioRecordInitError(errorMessage: String?) {
                        Log.w(WEBRTC_TAG, "AudioRecord init error: $errorMessage")
                    }

                    override fun onWebRtcAudioRecordStartError(
                        errorCode: JavaAudioDeviceModule.AudioRecordStartErrorCode?,
                        errorMessage: String?,
                    ) {
                        Log.w(WEBRTC_TAG, "AudioRecord start error [$errorCode]: $errorMessage")
                    }

                    override fun onWebRtcAudioRecordError(errorMessage: String?) {
                        Log.w(WEBRTC_TAG, "AudioRecord runtime error: $errorMessage")
                    }
                })
                .setAudioTrackErrorCallback(object : JavaAudioDeviceModule.AudioTrackErrorCallback {
                    override fun onWebRtcAudioTrackInitError(errorMessage: String?) {
                        Log.w(WEBRTC_TAG, "AudioTrack init error: $errorMessage")
                    }

                    override fun onWebRtcAudioTrackStartError(
                        errorCode: JavaAudioDeviceModule.AudioTrackStartErrorCode?,
                        errorMessage: String?,
                    ) {
                        Log.w(WEBRTC_TAG, "AudioTrack start error [$errorCode]: $errorMessage")
                    }

                    override fun onWebRtcAudioTrackError(errorMessage: String?) {
                        Log.w(WEBRTC_TAG, "AudioTrack runtime error: $errorMessage")
                    }
                })
                .createAudioDeviceModule()
            adm.setMicrophoneMute(isLocallyMuted)
            audioDeviceModule = adm

            val pcfBuilder = PeerConnectionFactory.builder()
                .setOptions(PeerConnectionFactory.Options())
                .setAudioDeviceModule(adm)
            if (currentEgl != null) {
                pcfBuilder
                    .setVideoEncoderFactory(
                        DefaultVideoEncoderFactory(currentEgl.eglBaseContext, true, true)
                    )
                    .setVideoDecoderFactory(
                        DefaultVideoDecoderFactory(currentEgl.eglBaseContext)
                    )
            }
            val pcf = pcfBuilder.createPeerConnectionFactory()
            factory = pcf

            val iceServers = buildIceServers()
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
            }

            val pc = pcf.createPeerConnection(
                rtcConfig,
                object : PeerConnection.Observer {
                    override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

                    override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                        if (isDisposed) return
                        _iceState.value = newState
                        Log.d(WEBRTC_TAG, "ICE state -> $newState")
                    }

                    override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit

                    override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit

                    override fun onIceCandidate(candidate: IceCandidate?) {
                        if (candidate != null && !isDisposed) {
                            onIceCandidate(candidate)
                        }
                    }

                    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit

                    override fun onAddStream(stream: MediaStream?) {
                        if (isDisposed) return
                        stream?.audioTracks?.firstOrNull()?.let { handleRemoteTrack(it) }
                        stream?.videoTracks?.firstOrNull()?.let { handleRemoteTrack(it) }
                    }

                    override fun onRemoveStream(stream: MediaStream?) = Unit

                    override fun onDataChannel(dataChannel: DataChannel?) = Unit

                    override fun onRenegotiationNeeded() = Unit

                    override fun onTrack(transceiver: RtpTransceiver?) {
                        if (isDisposed) return
                        handleRemoteTrack(transceiver?.receiver?.track())
                    }

                    override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                        if (isDisposed) return
                        handleRemoteTrack(receiver?.track())
                    }
                },
            ) ?: return null

            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val source = pcf.createAudioSource(audioConstraints)
            val track = pcf.createAudioTrack("faizo_audio_track", source).apply {
                setEnabled(!isLocallyMuted)
                setVolume(1.0)
            }
            audioSource = source
            localAudioTrack = track
            pc.addTrack(track, listOf("faizo_voice_stream"))

            if (isVideo && currentEgl != null) {
                val localVideoReady = setupLocalVideoTrack(pcf, pc, currentEgl)
                if (!localVideoReady) {
                    runCatching {
                        pc.addTransceiver(
                            MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO,
                            RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.RECV_ONLY),
                        )
                    }
                }
            }

            peerConnection = pc
            isRemoteDescriptionSet = false
            lastAppliedAnswerSdp = null
            lastAppliedOfferSdp = null
            pendingRemoteCandidates.clear()
            seenCandidateKeys.clear()
            pc
        } catch (e: Exception) {
            Log.e(WEBRTC_TAG, "Failed to initialize WebRTC PeerConnection", e)
            _callError.value = "Media engine could not initialize."
            null
        }
    }

    private fun handleRemoteTrack(track: MediaStreamTrack?) {
        if (isDisposed || track == null) return
        when (track) {
            is AudioTrack -> {
                track.setEnabled(true)
                track.setVolume(1.0)
            }
            is VideoTrack -> {
                track.setEnabled(true)
                if (_remoteVideoTrack.value !== track) {
                    _remoteVideoTrack.value = track
                }
            }
        }
    }

    private fun setupLocalVideoTrack(
        pcf: PeerConnectionFactory,
        pc: PeerConnection,
        currentEgl: EglBase,
    ): Boolean {
        return try {
            val enumerator: CameraEnumerator = if (Camera2Enumerator.isSupported(appContext)) {
                Camera2Enumerator(appContext)
            } else {
                Camera1Enumerator(true)
            }
            val deviceNames = enumerator.deviceNames
            val frontName = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            val chosenName = frontName ?: deviceNames.firstOrNull()
            if (chosenName == null) {
                _callError.value = "No camera found on this device."
                return false
            }
            _isFrontCamera.value = enumerator.isFrontFacing(chosenName)

            val supportedFormats = runCatching { enumerator.getSupportedFormats(chosenName) }
                .getOrNull()
                .orEmpty()
            val (captureWidth, captureHeight, captureFps) = selectPreferredCaptureFormat(supportedFormats)
            activeCaptureFormat = Triple(captureWidth, captureHeight, captureFps)

            val eventsHandler = object : CameraVideoCapturer.CameraEventsHandler {
                override fun onCameraError(errorDescription: String?) {
                    Log.w(WEBRTC_TAG, "Camera error: $errorDescription")
                }

                override fun onCameraDisconnected() {
                    Log.w(WEBRTC_TAG, "Camera disconnected")
                }

                override fun onCameraFreezed(errorDescription: String?) {
                    Log.w(WEBRTC_TAG, "Camera freezed: $errorDescription")
                }

                override fun onCameraOpening(cameraName: String?) = Unit
                override fun onFirstFrameAvailable() = Unit
                override fun onCameraClosed() = Unit
            }

            val capturer = enumerator.createCapturer(chosenName, eventsHandler) ?: return false
            val textureHelper = SurfaceTextureHelper.create("FaizoVideoThread", currentEgl.eglBaseContext)
            val source = pcf.createVideoSource(capturer.isScreencast)
            capturer.initialize(textureHelper, appContext, source.capturerObserver)
            if (_isCameraEnabled.value) {
                capturer.startCapture(captureWidth, captureHeight, captureFps)
                isCapturingVideo = true
            }

            val track = pcf.createVideoTrack("faizo_video_track", source).apply {
                setEnabled(_isCameraEnabled.value)
            }
            videoCapturer = capturer
            surfaceTextureHelper = textureHelper
            videoSource = source
            localVideoTrackInternal = track
            _localVideoTrack.value = track
            pc.addTrack(track, listOf("faizo_voice_stream"))
            true
        } catch (e: Exception) {
            Log.w(WEBRTC_TAG, "Failed to start local camera capture", e)
            _callError.value = "Camera preview could not start."
            false
        }
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> {
        val list = DEFAULT_STUN_URLS
            .map { PeerConnection.IceServer.builder(it).createIceServer() }
            .toMutableList()
        val turnUrls = parseIceUrls(BuildConfig.TURN_SERVER_URL)
        val user = BuildConfig.TURN_USERNAME.trim()
        val cred = BuildConfig.TURN_CREDENTIAL.trim()
        turnUrls.forEach { url ->
            val builder = PeerConnection.IceServer.builder(url)
            if (user.isNotBlank()) builder.setUsername(user)
            if (cred.isNotBlank()) builder.setPassword(cred)
            list.add(builder.createIceServer())
        }
        return list
    }

    fun startAsCaller(
        isVideo: Boolean = false,
        onOfferCreated: (String) -> Unit,
        onIceCandidate: (IceCandidate) -> Unit,
    ) {
        runOnWorker {
            val pc = ensurePeerConnection(isVideo = isVideo, onIceCandidate = onIceCandidate) ?: return@runOnWorker
            val sdpConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
            }
            pc.createOffer(
                object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null || isDisposed) return
                        runOnWorker {
                            val activePc = peerConnection ?: return@runOnWorker
                            activePc.setLocalDescription(
                                object : SimpleSdpObserver() {
                                    override fun onSetSuccess() {
                                        if (!isDisposed) onOfferCreated(desc.description)
                                    }

                                    override fun onSetFailure(error: String?) {
                                        _callError.value = error ?: "Failed to set local offer."
                                    }
                                },
                                desc,
                            )
                        }
                    }

                    override fun onCreateFailure(error: String?) {
                        _callError.value = error ?: "Failed to create call offer."
                    }
                },
                sdpConstraints,
            )
        }
    }

    fun applyRemoteAnswer(answerSdp: String) {
        runOnWorker {
            val pc = peerConnection ?: return@runOnWorker
            if (lastAppliedAnswerSdp == answerSdp) return@runOnWorker
            val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
            pc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        runOnWorker {
                            lastAppliedAnswerSdp = answerSdp
                            val activePc = peerConnection ?: return@runOnWorker
                            flushPendingCandidates(activePc)
                        }
                    }

                    override fun onSetFailure(error: String?) {
                        Log.w(WEBRTC_TAG, "Failed to set remote answer: $error")
                    }
                },
                remoteDesc,
            )
        }
    }

    fun restartIceAsCaller(
        isVideo: Boolean,
        onOfferCreated: (String) -> Unit,
    ) {
        runOnWorker {
            val pc = peerConnection ?: return@runOnWorker
            val sdpConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
                mandatory.add(MediaConstraints.KeyValuePair("IceRestart", "true"))
            }
            pc.createOffer(
                object : SimpleSdpObserver() {
                    override fun onCreateSuccess(desc: SessionDescription?) {
                        if (desc == null || isDisposed) return
                        runOnWorker {
                            val activePc = peerConnection ?: return@runOnWorker
                            activePc.setLocalDescription(
                                object : SimpleSdpObserver() {
                                    override fun onSetSuccess() {
                                        if (!isDisposed) onOfferCreated(desc.description)
                                    }
                                },
                                desc,
                            )
                        }
                    }
                },
                sdpConstraints,
            )
        }
    }

    fun startAsCallee(
        offerSdp: String,
        isVideo: Boolean = false,
        onAnswerCreated: (String) -> Unit,
        onIceCandidate: (IceCandidate) -> Unit,
    ) {
        runOnWorker {
            val pc = ensurePeerConnection(isVideo = isVideo, onIceCandidate = onIceCandidate) ?: return@runOnWorker
            if (lastAppliedOfferSdp == offerSdp) return@runOnWorker
            val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
            pc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        runOnWorker {
                            lastAppliedOfferSdp = offerSdp
                            val activePc = peerConnection ?: return@runOnWorker
                            flushPendingCandidates(activePc)
                            val sdpConstraints = MediaConstraints().apply {
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
                                mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", if (isVideo) "true" else "false"))
                            }
                            activePc.createAnswer(
                                object : SimpleSdpObserver() {
                                    override fun onCreateSuccess(desc: SessionDescription?) {
                                        if (desc == null || isDisposed) return
                                        runOnWorker {
                                            val currentPc = peerConnection ?: return@runOnWorker
                                            currentPc.setLocalDescription(
                                                object : SimpleSdpObserver() {
                                                    override fun onSetSuccess() {
                                                        if (!isDisposed) onAnswerCreated(desc.description)
                                                    }

                                                    override fun onSetFailure(error: String?) {
                                                        _callError.value = error ?: "Failed to set local answer."
                                                    }
                                                },
                                                desc,
                                            )
                                        }
                                    }

                                    override fun onCreateFailure(error: String?) {
                                        _callError.value = error ?: "Failed to create call answer."
                                    }
                                },
                                sdpConstraints,
                            )
                        }
                    }

                    override fun onSetFailure(error: String?) {
                        _callError.value = error ?: "Failed to apply incoming call offer."
                    }
                },
                remoteOffer,
            )
        }
    }

    fun addRemoteIceCandidate(
        candidateId: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidateSdp: String,
    ) {
        runOnWorker {
            if (!seenCandidateKeys.add(candidateId)) return@runOnWorker
            val candidate = IceCandidate(sdpMid, sdpMLineIndex, candidateSdp)
            val pc = peerConnection
            if (pc != null && isRemoteDescriptionSet) {
                pc.addIceCandidate(candidate)
            } else {
                pendingRemoteCandidates.add(candidate)
            }
        }
    }

    private fun flushPendingCandidates(pc: PeerConnection) {
        isRemoteDescriptionSet = true
        pendingRemoteCandidates.forEach { pc.addIceCandidate(it) }
        pendingRemoteCandidates.clear()
    }

    fun setMuted(muted: Boolean) {
        isLocallyMuted = muted
        runOnWorker {
            try {
                audioDeviceModule?.setMicrophoneMute(muted)
                localAudioTrack?.setEnabled(!muted)
            } catch (e: Exception) {
                Log.w(WEBRTC_TAG, "Failed to update mic track mute state", e)
            }
        }
    }

    fun setVideoEnabled(enabled: Boolean) {
        _isCameraEnabled.value = enabled
        runOnWorker {
            try {
                localVideoTrackInternal?.setEnabled(enabled)
                val capturer = videoCapturer
                if (capturer != null) {
                    if (enabled && !isCapturingVideo) {
                        val (w, h, fps) = activeCaptureFormat ?: Triple(640, 480, 24)
                        runCatching {
                            capturer.startCapture(w, h, fps)
                            isCapturingVideo = true
                        }.onFailure { err ->
                            Log.w(WEBRTC_TAG, "Failed to resume camera capture", err)
                        }
                    } else if (!enabled && isCapturingVideo) {
                        runCatching { capturer.stopCapture() }
                        isCapturingVideo = false
                    }
                }
            } catch (e: Exception) {
                Log.w(WEBRTC_TAG, "Failed to update video track state", e)
            }
        }
    }

    fun switchCamera() {
        runOnWorker {
            try {
                videoCapturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                    override fun onCameraSwitchDone(isFront: Boolean) {
                        _isFrontCamera.value = isFront
                    }

                    override fun onCameraSwitchError(errorDescription: String?) {
                        Log.w(WEBRTC_TAG, "Switch camera failed: $errorDescription")
                    }
                })
            } catch (e: Exception) {
                Log.w(WEBRTC_TAG, "Failed to switch camera", e)
            }
        }
    }

    fun dispose() {
        if (isDisposed) return
        isDisposed = true

        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        _eglBaseContextFlow.value = null
        _iceState.value = null
        _callError.value = null
        _isCameraEnabled.value = true
        _isFrontCamera.value = true
        isLocallyMuted = false

        runCatching {
            executor.execute {
                if (isCapturingVideo) {
                    runCatching { videoCapturer?.stopCapture() }
                    isCapturingVideo = false
                }
                runCatching { videoCapturer?.dispose() }
                videoCapturer = null
                activeCaptureFormat = null

                runCatching {
                    peerConnection?.close()
                    peerConnection?.dispose()
                }
                peerConnection = null

                runCatching {
                    localVideoTrackInternal?.setEnabled(false)
                    localVideoTrackInternal?.dispose()
                }
                localVideoTrackInternal = null

                runCatching { videoSource?.dispose() }
                videoSource = null

                runCatching { surfaceTextureHelper?.dispose() }
                surfaceTextureHelper = null

                runCatching {
                    localAudioTrack?.setEnabled(false)
                    localAudioTrack?.dispose()
                }
                localAudioTrack = null

                runCatching { audioSource?.dispose() }
                audioSource = null

                runCatching { factory?.dispose() }
                factory = null

                runCatching { audioDeviceModule?.release() }
                audioDeviceModule = null

                runCatching { eglBase?.release() }
                eglBase = null

                isRemoteDescriptionSet = false
                pendingRemoteCandidates.clear()
                seenCandidateKeys.clear()
            }
            executor.shutdown()
        }
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(desc: SessionDescription?) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String?) = Unit
        override fun onSetFailure(error: String?) = Unit
    }

    companion object {
        internal val DEFAULT_STUN_URLS = listOf(
            "stun:stun.l.google.com:19302",
            "stun:stun1.l.google.com:19302",
            "stun:stun2.l.google.com:19302",
            "stun:stun3.l.google.com:19302",
            "stun:stun4.l.google.com:19302",
            "stun:stun.cloudflare.com:3478",
        )

        @Volatile
        private var factoryGlobalsInitialized = false

        private fun ensureFactoryInitialized(appContext: Context) {
            if (factoryGlobalsInitialized) return
            synchronized(this) {
                if (factoryGlobalsInitialized) return
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
                factoryGlobalsInitialized = true
            }
        }

        internal fun parseIceUrls(raw: String): List<String> {
            return raw.split(",", ";", "\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
        }

        internal fun selectPreferredCaptureFormat(
            formats: List<CameraEnumerationAndroid.CaptureFormat>,
            targetWidth: Int = 640,
            targetHeight: Int = 480,
            targetFps: Int = 24,
        ): Triple<Int, Int, Int> {
            if (formats.isEmpty()) return Triple(targetWidth, targetHeight, targetFps)
            val preferred = formats
                .filter { it.width >= 320 && it.height >= 240 && it.width <= 1280 && it.height <= 720 }
                .ifEmpty { formats }
            val best = preferred.minByOrNull { fmt ->
                abs(fmt.width - targetWidth) + abs(fmt.height - targetHeight)
            } ?: return Triple(targetWidth, targetHeight, targetFps)

            val rawMin = best.framerate?.min ?: targetFps
            val rawMax = best.framerate?.max ?: targetFps
            val minFps = (if (rawMin > 1000) rawMin / 1000 else rawMin).coerceAtLeast(10)
            val maxFps = (if (rawMax > 1000) rawMax / 1000 else rawMax).coerceAtLeast(minFps)
            val chosenFps = targetFps.coerceIn(minFps, maxFps)
            return Triple(best.width, best.height, chosenFps)
        }
    }
}
