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
import org.webrtc.SoftwareVideoDecoderFactory
import org.webrtc.SoftwareVideoEncoderFactory
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoDecoderFactory
import org.webrtc.VideoEncoderFactory
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.abs

private const val WEBRTC_TAG = "WebRtcVoiceCall"

internal object WebRtcEngineGlobals {
    @Volatile
    private var factoryGlobalsInitialized = false

    fun ensureInitialized(appContext: Context): Boolean {
        if (factoryGlobalsInitialized) return true
        return synchronized(this) {
            if (factoryGlobalsInitialized) return@synchronized true
            try {
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .setEnableInternalTracer(false)
                        .createInitializationOptions()
                )
                factoryGlobalsInitialized = true
                true
            } catch (t: Throwable) {
                Log.e(WEBRTC_TAG, "PeerConnectionFactory.initialize failed", t)
                false
            }
        }
    }
}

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
        try {
            executor.execute {
                if (isDisposed) return@execute
                try {
                    block()
                } catch (t: Throwable) {
                    Log.e(WEBRTC_TAG, "Uncaught WebRTC worker error", t)
                    if (!isDisposed && _callError.value == null) {
                        _callError.value = "Call media engine encountered an error."
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w(WEBRTC_TAG, "Failed to schedule WebRTC task", t)
        }
    }

    private fun createSafeEglBase(): EglBase? {
        return try {
            EglBase.create(null, EglBase.CONFIG_PLAIN)
        } catch (t: Throwable) {
            Log.w(WEBRTC_TAG, "Default EglBase.create failed, falling back to Egl10", t)
            try {
                EglBase.createEgl10(EglBase.CONFIG_PLAIN)
            } catch (t2: Throwable) {
                Log.e(WEBRTC_TAG, "All EglBase creation attempts failed", t2)
                null
            }
        }
    }

    private fun createSafeAudioDeviceModule(): JavaAudioDeviceModule {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val useHwAec = runCatching { AcousticEchoCanceler.isAvailable() }.getOrDefault(false)
        val useHwNs = runCatching { NoiseSuppressor.isAvailable() }.getOrDefault(false)

        val recordCallbacks = object : JavaAudioDeviceModule.AudioRecordErrorCallback {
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
        }
        val trackCallbacks = object : JavaAudioDeviceModule.AudioTrackErrorCallback {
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
        }

        return try {
            JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                .setAudioAttributes(audioAttributes)
                .setUseHardwareAcousticEchoCanceler(useHwAec)
                .setUseHardwareNoiseSuppressor(useHwNs)
                .setAudioRecordErrorCallback(recordCallbacks)
                .setAudioTrackErrorCallback(trackCallbacks)
                .createAudioDeviceModule()
        } catch (t: Throwable) {
            Log.w(WEBRTC_TAG, "Primary JavaAudioDeviceModule init failed, retrying safe fallback", t)
            JavaAudioDeviceModule.builder(appContext)
                .setAudioSource(MediaRecorder.AudioSource.MIC)
                .setAudioAttributes(audioAttributes)
                .setUseHardwareAcousticEchoCanceler(false)
                .setUseHardwareNoiseSuppressor(false)
                .setAudioRecordErrorCallback(recordCallbacks)
                .setAudioTrackErrorCallback(trackCallbacks)
                .createAudioDeviceModule()
        }
    }

    private fun createSafeEncoderFactory(eglContext: EglBase.Context): VideoEncoderFactory {
        return try {
            DefaultVideoEncoderFactory(eglContext, true, false)
        } catch (t: Throwable) {
            Log.w(WEBRTC_TAG, "Hardware VideoEncoderFactory failed, falling back to software", t)
            SoftwareVideoEncoderFactory()
        }
    }

    private fun createSafeDecoderFactory(eglContext: EglBase.Context): VideoDecoderFactory {
        return try {
            DefaultVideoDecoderFactory(eglContext)
        } catch (t: Throwable) {
            Log.w(WEBRTC_TAG, "Hardware VideoDecoderFactory failed, falling back to software", t)
            SoftwareVideoDecoderFactory()
        }
    }

    private fun ensurePeerConnection(
        isVideo: Boolean,
        onIceCandidate: (IceCandidate) -> Unit,
    ): PeerConnection? {
        if (isDisposed) return null
        peerConnection?.let { return it }

        return try {
            if (!WebRtcEngineGlobals.ensureInitialized(appContext)) {
                _callError.value = "Media engine could not initialize."
                return null
            }

            val currentEgl = if (isVideo) {
                createSafeEglBase()?.also {
                    eglBase = it
                    _eglBaseContextFlow.value = it.eglBaseContext
                }
            } else {
                null
            }

            val adm = createSafeAudioDeviceModule().apply {
                setMicrophoneMute(isLocallyMuted)
            }
            audioDeviceModule = adm

            val pcfBuilder = PeerConnectionFactory.builder()
                .setOptions(PeerConnectionFactory.Options())
                .setAudioDeviceModule(adm)
            if (currentEgl != null) {
                pcfBuilder
                    .setVideoEncoderFactory(createSafeEncoderFactory(currentEgl.eglBaseContext))
                    .setVideoDecoderFactory(createSafeDecoderFactory(currentEgl.eglBaseContext))
            }
            val pcf = pcfBuilder.createPeerConnectionFactory()
            factory = pcf

            val iceServers = buildIceServers()
            val rtcConfig = PeerConnection.RTCConfiguration(iceServers).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
                bundlePolicy = PeerConnection.BundlePolicy.MAXBUNDLE
                rtcpMuxPolicy = PeerConnection.RtcpMuxPolicy.REQUIRE
                tcpCandidatePolicy = PeerConnection.TcpCandidatePolicy.ENABLED
                iceCandidatePoolSize = 2
            }

            val pc = pcf.createPeerConnection(
                rtcConfig,
                object : PeerConnection.Observer {
                    override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

                    override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                        if (isDisposed) return
                        runCatching {
                            _iceState.value = newState
                            Log.d(WEBRTC_TAG, "ICE state -> $newState")
                        }
                    }

                    override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit

                    override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit

                    override fun onIceCandidate(candidate: IceCandidate?) {
                        if (candidate != null && !isDisposed) {
                            runCatching { onIceCandidate(candidate) }
                        }
                    }

                    override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit

                    override fun onAddStream(stream: MediaStream?) {
                        if (isDisposed) return
                        runCatching {
                            stream?.audioTracks?.firstOrNull()?.let { handleRemoteTrack(it) }
                            stream?.videoTracks?.firstOrNull()?.let { handleRemoteTrack(it) }
                        }
                    }

                    override fun onRemoveStream(stream: MediaStream?) = Unit

                    override fun onDataChannel(dataChannel: DataChannel?) = Unit

                    override fun onRenegotiationNeeded() = Unit

                    override fun onTrack(transceiver: RtpTransceiver?) {
                        if (isDisposed) return
                        runCatching { handleRemoteTrack(transceiver?.receiver?.track()) }
                    }

                    override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                        if (isDisposed) return
                        runCatching { handleRemoteTrack(receiver?.track()) }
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

            if (isVideo) {
                val localVideoReady = if (currentEgl != null) {
                    setupLocalVideoTrack(pcf, pc, currentEgl)
                } else {
                    false
                }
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
        } catch (t: Throwable) {
            Log.e(WEBRTC_TAG, "Failed to initialize WebRTC PeerConnection", t)
            _callError.value = "Media engine could not initialize."
            null
        }
    }

    private fun handleRemoteTrack(track: MediaStreamTrack?) {
        if (isDisposed || track == null) return
        when (track) {
            is AudioTrack -> {
                runCatching {
                    track.setEnabled(true)
                    track.setVolume(1.0)
                }
            }
            is VideoTrack -> {
                runCatching {
                    track.setEnabled(true)
                    if (_remoteVideoTrack.value !== track) {
                        _remoteVideoTrack.value = track
                    }
                }
            }
        }
    }

    private fun activateRemoteTracksOnReceivers(pc: PeerConnection) {
        runCatching {
            pc.receivers.forEach { receiver ->
                handleRemoteTrack(receiver.track())
            }
        }
    }

    private fun setupLocalVideoTrack(
        pcf: PeerConnectionFactory,
        pc: PeerConnection,
        currentEgl: EglBase,
    ): Boolean {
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

        val enumerators = buildList<CameraEnumerator> {
            runCatching {
                if (Camera2Enumerator.isSupported(appContext)) {
                    add(Camera2Enumerator(appContext))
                }
            }
            runCatching {
                add(Camera1Enumerator(true))
            }
        }

        for (enumerator in enumerators) {
            var capturer: CameraVideoCapturer? = null
            var textureHelper: SurfaceTextureHelper? = null
            var source: VideoSource? = null
            try {
                val deviceNames = enumerator.deviceNames ?: continue
                val frontName = deviceNames.firstOrNull { runCatching { enumerator.isFrontFacing(it) }.getOrDefault(false) }
                val chosenName = frontName ?: deviceNames.firstOrNull() ?: continue
                _isFrontCamera.value = runCatching { enumerator.isFrontFacing(chosenName) }.getOrDefault(true)

                val supportedFormats = runCatching { enumerator.getSupportedFormats(chosenName) }
                    .getOrNull()
                    .orEmpty()
                val (captureWidth, captureHeight, captureFps) = selectPreferredCaptureFormat(supportedFormats)

                capturer = enumerator.createCapturer(chosenName, eventsHandler) ?: continue
                textureHelper = SurfaceTextureHelper.create("FaizoVideoThread", currentEgl.eglBaseContext)
                if (textureHelper == null) {
                    runCatching { capturer.dispose() }
                    continue
                }
                source = pcf.createVideoSource(capturer.isScreencast)
                capturer.initialize(textureHelper, appContext, source.capturerObserver)

                var chosenFormat = Triple(captureWidth, captureHeight, captureFps)
                if (_isCameraEnabled.value) {
                    val startedPrimary = runCatching {
                        capturer.startCapture(captureWidth, captureHeight, captureFps)
                        true
                    }.getOrDefault(false)

                    if (!startedPrimary) {
                        val startedSafe = runCatching {
                            capturer.startCapture(320, 240, 15)
                            chosenFormat = Triple(320, 240, 15)
                            true
                        }.getOrDefault(false)
                        if (!startedSafe) {
                            runCatching { capturer.dispose() }
                            runCatching { source.dispose() }
                            runCatching { textureHelper.dispose() }
                            continue
                        }
                    }
                    isCapturingVideo = true
                }

                activeCaptureFormat = chosenFormat
                val track = pcf.createVideoTrack("faizo_video_track", source).apply {
                    setEnabled(_isCameraEnabled.value)
                }
                videoCapturer = capturer
                surfaceTextureHelper = textureHelper
                videoSource = source
                localVideoTrackInternal = track
                _localVideoTrack.value = track
                pc.addTrack(track, listOf("faizo_voice_stream"))
                return true
            } catch (t: Throwable) {
                runCatching { capturer?.stopCapture() }
                runCatching { capturer?.dispose() }
                runCatching { source?.dispose() }
                runCatching { textureHelper?.dispose() }
                Log.w(WEBRTC_TAG, "Camera enumerator ${enumerator::class.simpleName} failed, trying fallback", t)
            }
        }

        _callError.value = "Camera preview could not start."
        return false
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
                            activateRemoteTracksOnReceivers(activePc)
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
                            activateRemoteTracksOnReceivers(activePc)
                            if (isVideo && localVideoTrackInternal != null) {
                                runCatching {
                                    activePc.transceivers
                                        .filter { it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO }
                                        .forEach { transceiver ->
                                            if (transceiver.sender.track() == null) {
                                                transceiver.sender.setTrack(localVideoTrackInternal, false)
                                            }
                                            if (transceiver.direction != RtpTransceiver.RtpTransceiverDirection.SEND_RECV) {
                                                transceiver.direction = RtpTransceiver.RtpTransceiverDirection.SEND_RECV
                                            }
                                        }
                                }
                            }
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
        pendingRemoteCandidates.forEach { cand -> runCatching { pc.addIceCandidate(cand) } }
        pendingRemoteCandidates.clear()
    }

    fun setMuted(muted: Boolean) {
        isLocallyMuted = muted
        runOnWorker {
            runCatching { audioDeviceModule?.setMicrophoneMute(muted) }
            runCatching { localAudioTrack?.setEnabled(!muted) }
        }
    }

    fun setVideoEnabled(enabled: Boolean) {
        _isCameraEnabled.value = enabled
        runOnWorker {
            runCatching { localVideoTrackInternal?.setEnabled(enabled) }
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
        }
    }

    fun switchCamera() {
        runOnWorker {
            runCatching {
                videoCapturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
                    override fun onCameraSwitchDone(isFront: Boolean) {
                        _isFrontCamera.value = isFront
                    }

                    override fun onCameraSwitchError(errorDescription: String?) {
                        Log.w(WEBRTC_TAG, "Switch camera failed: $errorDescription")
                    }
                })
            }.onFailure { err ->
                Log.w(WEBRTC_TAG, "Failed to switch camera", err)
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

                val eglToRelease = eglBase
                eglBase = null
                if (eglToRelease != null) {
                    // Yield briefly so Compose UI VideoSinks can release EGL surfaces before shared context dies
                    runCatching { Thread.sleep(120L) }
                    runCatching { eglToRelease.release() }
                }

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
