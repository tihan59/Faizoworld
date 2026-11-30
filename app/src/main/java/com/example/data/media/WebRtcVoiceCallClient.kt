package com.example.data.media

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val WEBRTC_TAG = "WebRtcVoiceCall"

class WebRtcVoiceCallClient(context: Context) {
    private val appContext = context.applicationContext
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FaizoWebRtcWorker").apply { isDaemon = true }
    }

    @Volatile
    private var isDisposed = false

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

    private var isRemoteDescriptionSet = false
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

            val adm = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            audioDeviceModule = adm

            val pcfBuilder = PeerConnectionFactory.builder()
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

                    override fun onAddStream(stream: MediaStream?) = Unit

                    override fun onRemoveStream(stream: MediaStream?) = Unit

                    override fun onDataChannel(dataChannel: DataChannel?) = Unit

                    override fun onRenegotiationNeeded() = Unit

                    override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                        val track = receiver?.track()
                        when (track) {
                            is AudioTrack -> {
                                track.setEnabled(true)
                                track.setVolume(1.0)
                            }
                            is VideoTrack -> {
                                track.setEnabled(true)
                                _remoteVideoTrack.value = track
                            }
                        }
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
                setEnabled(true)
                setVolume(1.0)
            }
            audioSource = source
            localAudioTrack = track
            pc.addTrack(track, listOf("faizo_voice_stream"))

            if (isVideo && currentEgl != null) {
                setupLocalVideoTrack(pcf, pc, currentEgl)
            }

            peerConnection = pc
            isRemoteDescriptionSet = false
            pendingRemoteCandidates.clear()
            seenCandidateKeys.clear()
            pc
        } catch (e: Exception) {
            Log.e(WEBRTC_TAG, "Failed to initialize WebRTC PeerConnection", e)
            _callError.value = "Media engine could not initialize."
            null
        }
    }

    private fun setupLocalVideoTrack(
        pcf: PeerConnectionFactory,
        pc: PeerConnection,
        currentEgl: EglBase,
    ) {
        try {
            val enumerator = Camera2Enumerator(appContext)
            val deviceNames = enumerator.deviceNames
            val frontName = deviceNames.firstOrNull { enumerator.isFrontFacing(it) }
            val chosenName = frontName ?: deviceNames.firstOrNull()
            if (chosenName == null) {
                _callError.value = "No camera found on this device."
                return
            }
            _isFrontCamera.value = enumerator.isFrontFacing(chosenName)

            val capturer = enumerator.createCapturer(chosenName, null) ?: return
            val textureHelper = SurfaceTextureHelper.create("FaizoVideoThread", currentEgl.eglBaseContext)
            val source = pcf.createVideoSource(capturer.isScreencast)
            capturer.initialize(textureHelper, appContext, source.capturerObserver)
            capturer.startCapture(480, 360, 24)

            val track = pcf.createVideoTrack("faizo_video_track", source).apply {
                setEnabled(true)
            }
            videoCapturer = capturer
            surfaceTextureHelper = textureHelper
            videoSource = source
            localVideoTrackInternal = track
            _isCameraEnabled.value = true
            _localVideoTrack.value = track
            pc.addTrack(track, listOf("faizo_voice_stream"))
        } catch (e: Exception) {
            Log.w(WEBRTC_TAG, "Failed to start local camera capture", e)
            _callError.value = "Camera preview could not start."
        }
    }

    private fun buildIceServers(): List<PeerConnection.IceServer> {
        val list = mutableListOf(
            PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer(),
            PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer(),
        )
        val turnUrl = BuildConfig.TURN_SERVER_URL.trim()
        if (turnUrl.isNotBlank()) {
            val builder = PeerConnection.IceServer.builder(turnUrl)
            if (BuildConfig.TURN_USERNAME.isNotBlank()) {
                builder.setUsername(BuildConfig.TURN_USERNAME.trim())
            }
            if (BuildConfig.TURN_CREDENTIAL.isNotBlank()) {
                builder.setPassword(BuildConfig.TURN_CREDENTIAL.trim())
            }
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
            if (isRemoteDescriptionSet) return@runOnWorker
            val remoteDesc = SessionDescription(SessionDescription.Type.ANSWER, answerSdp)
            pc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        runOnWorker {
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

    fun startAsCallee(
        offerSdp: String,
        isVideo: Boolean = false,
        onAnswerCreated: (String) -> Unit,
        onIceCandidate: (IceCandidate) -> Unit,
    ) {
        runOnWorker {
            val pc = ensurePeerConnection(isVideo = isVideo, onIceCandidate = onIceCandidate) ?: return@runOnWorker
            val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, offerSdp)
            pc.setRemoteDescription(
                object : SimpleSdpObserver() {
                    override fun onSetSuccess() {
                        runOnWorker {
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
        runOnWorker {
            try {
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

        runCatching {
            executor.execute {
                try {
                    videoCapturer?.stopCapture()
                } catch (_: Exception) {
                }
                try {
                    videoCapturer?.dispose()
                } catch (_: Exception) {
                }
                videoCapturer = null

                try {
                    localVideoTrackInternal?.setEnabled(false)
                    localVideoTrackInternal?.dispose()
                } catch (_: Exception) {
                }
                localVideoTrackInternal = null

                try {
                    videoSource?.dispose()
                } catch (_: Exception) {
                }
                videoSource = null

                try {
                    surfaceTextureHelper?.dispose()
                } catch (_: Exception) {
                }
                surfaceTextureHelper = null

                try {
                    localAudioTrack?.setEnabled(false)
                    localAudioTrack?.dispose()
                } catch (_: Exception) {
                }
                localAudioTrack = null

                try {
                    audioSource?.dispose()
                } catch (_: Exception) {
                }
                audioSource = null

                try {
                    peerConnection?.close()
                    peerConnection?.dispose()
                } catch (_: Exception) {
                }
                peerConnection = null

                try {
                    factory?.dispose()
                } catch (_: Exception) {
                }
                factory = null

                try {
                    audioDeviceModule?.release()
                } catch (_: Exception) {
                }
                audioDeviceModule = null

                try {
                    eglBase?.release()
                } catch (_: Exception) {
                }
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
        @Volatile
        private var factoryGlobalsInitialized = false

        private fun ensureFactoryInitialized(appContext: Context) {
            if (factoryGlobalsInitialized) return
            synchronized(this) {
                if (factoryGlobalsInitialized) return
                PeerConnectionFactory.initialize(
                    PeerConnectionFactory.InitializationOptions.builder(appContext)
                        .createInitializationOptions()
                )
                factoryGlobalsInitialized = true
            }
        }
    }
}
