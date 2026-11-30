package com.example.data.media

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.MAX_GROUP_MESH_PARTICIPANTS
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val MESH_TAG = "WebRtcMeshCall"

/**
 * Peer-to-peer Audio Mesh WebRTC client for small group voice calls (up to 4 total participants).
 * Uses deterministic offer initiation (`localUid < remoteUid`) to prevent SDP glare.
 */
class WebRtcMeshCallClient(
    context: Context,
    private val localUid: String,
    private val onSendSignal: (toUid: String, type: String, sdp: String) -> Unit,
    private val onSendIceCandidate: (targetUid: String, candidate: IceCandidate) -> Unit,
) {
    private val appContext = context.applicationContext
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "FaizoMeshWebRtcWorker").apply { isDaemon = true }
    }

    @Volatile
    private var isDisposed = false

    private var audioDeviceModule: JavaAudioDeviceModule? = null
    private var factory: PeerConnectionFactory? = null
    private var audioSource: AudioSource? = null
    private var localAudioTrack: AudioTrack? = null

    private data class PeerSession(
        val remoteUid: String,
        val pc: PeerConnection,
        var isRemoteDescriptionSet: Boolean = false,
        var offerSent: Boolean = false,
        var remoteOfferHandledSdp: String? = null,
        var remoteAnswerHandledSdp: String? = null,
        val pendingRemoteCandidates: MutableList<IceCandidate> = mutableListOf(),
    )

    private val peers = mutableMapOf<String, PeerSession>()
    private val peerStates = mutableMapOf<String, PeerConnection.IceConnectionState>()
    private val seenCandidateIds = mutableSetOf<String>()

    private val _combinedIceState = MutableStateFlow<PeerConnection.IceConnectionState?>(null)
    val combinedIceState: StateFlow<PeerConnection.IceConnectionState?> = _combinedIceState.asStateFlow()

    private val _connectedPeerUids = MutableStateFlow<Set<String>>(emptySet())
    val connectedPeerUids: StateFlow<Set<String>> = _connectedPeerUids.asStateFlow()

    private val _callError = MutableStateFlow<String?>(null)
    val callError: StateFlow<String?> = _callError.asStateFlow()

    private fun runOnWorker(block: () -> Unit) {
        if (isDisposed || executor.isShutdown) return
        runCatching {
            executor.execute {
                if (isDisposed) return@execute
                block()
            }
        }
    }

    private fun ensureFactoryAndTrack(): Pair<PeerConnectionFactory, AudioTrack>? {
        if (isDisposed) return null
        val existingFactory = factory
        val existingTrack = localAudioTrack
        if (existingFactory != null && existingTrack != null) {
            return existingFactory to existingTrack
        }
        return try {
            ensureFactoryInitialized(appContext)
            val adm = JavaAudioDeviceModule.builder(appContext)
                .setUseHardwareAcousticEchoCanceler(true)
                .setUseHardwareNoiseSuppressor(true)
                .createAudioDeviceModule()
            audioDeviceModule = adm

            val pcf = PeerConnectionFactory.builder()
                .setAudioDeviceModule(adm)
                .createPeerConnectionFactory()
            factory = pcf

            val audioConstraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val src = pcf.createAudioSource(audioConstraints)
            val track = pcf.createAudioTrack("faizo_mesh_audio_$localUid", src).apply {
                setEnabled(true)
                setVolume(1.0)
            }
            audioSource = src
            localAudioTrack = track
            pcf to track
        } catch (e: Exception) {
            Log.e(MESH_TAG, "Failed to initialize mesh audio engine", e)
            _callError.value = "Group voice engine could not initialize."
            null
        }
    }

    fun syncParticipants(joinedUids: List<String>) {
        val snapshot = joinedUids.toList()
        runOnWorker {
            val targetPeers = filterEligibleMeshPeers(snapshot, localUid)
            val removed = peers.keys.filter { it !in targetPeers }
            removed.forEach { remoteUid ->
                peers.remove(remoteUid)?.pc?.let { pc ->
                    runCatching { pc.close() }
                    runCatching { pc.dispose() }
                }
                peerStates.remove(remoteUid)
            }

            targetPeers.forEach { remoteUid ->
                val session = getOrCreatePeerSession(remoteUid) ?: return@forEach
                if (shouldInitiateOffer(localUid, remoteUid) && !session.offerSent) {
                    session.offerSent = true
                    createAndSendOffer(session)
                }
            }
            recomputeCombinedState()
        }
    }

    fun handleRemoteSignal(fromUid: String, type: String, sdp: String) {
        if (fromUid == localUid || fromUid.isBlank() || sdp.isBlank()) return
        runOnWorker {
            val session = getOrCreatePeerSession(fromUid) ?: return@runOnWorker
            if (type == "offer") {
                if (session.remoteOfferHandledSdp == sdp) return@runOnWorker
                session.remoteOfferHandledSdp = sdp
                val remoteOffer = SessionDescription(SessionDescription.Type.OFFER, sdp)
                session.pc.setRemoteDescription(
                    object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            runOnWorker {
                                val current = peers[fromUid] ?: return@runOnWorker
                                flushPendingCandidates(current)
                                createAndSendAnswer(current)
                            }
                        }

                        override fun onSetFailure(error: String?) {
                            Log.w(MESH_TAG, "Mesh remote offer error ($fromUid): $error")
                        }
                    },
                    remoteOffer,
                )
            } else if (type == "answer") {
                if (session.remoteAnswerHandledSdp == sdp || session.isRemoteDescriptionSet) return@runOnWorker
                session.remoteAnswerHandledSdp = sdp
                val remoteAnswer = SessionDescription(SessionDescription.Type.ANSWER, sdp)
                session.pc.setRemoteDescription(
                    object : SimpleSdpObserver() {
                        override fun onSetSuccess() {
                            runOnWorker {
                                val current = peers[fromUid] ?: return@runOnWorker
                                flushPendingCandidates(current)
                            }
                        }

                        override fun onSetFailure(error: String?) {
                            Log.w(MESH_TAG, "Mesh remote answer error ($fromUid): $error")
                        }
                    },
                    remoteAnswer,
                )
            }
        }
    }

    fun addRemoteIceCandidate(
        candidateId: String,
        fromUid: String,
        sdpMid: String,
        sdpMLineIndex: Int,
        candidateSdp: String,
    ) {
        if (fromUid == localUid) return
        runOnWorker {
            if (!seenCandidateIds.add(candidateId)) return@runOnWorker
            val session = getOrCreatePeerSession(fromUid) ?: return@runOnWorker
            val candidate = IceCandidate(sdpMid, sdpMLineIndex, candidateSdp)
            if (session.isRemoteDescriptionSet) {
                session.pc.addIceCandidate(candidate)
            } else {
                session.pendingRemoteCandidates.add(candidate)
            }
        }
    }

    fun setMuted(muted: Boolean) {
        runOnWorker {
            runCatching { localAudioTrack?.setEnabled(!muted) }
        }
    }

    fun dispose() {
        if (isDisposed) return
        isDisposed = true

        _connectedPeerUids.value = emptySet()
        _combinedIceState.value = null
        _callError.value = null

        runCatching {
            executor.execute {
                peers.values.forEach { session ->
                    runCatching { session.pc.close() }
                    runCatching { session.pc.dispose() }
                }
                peers.clear()
                peerStates.clear()
                seenCandidateIds.clear()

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
            }
            executor.shutdown()
        }
    }

    private fun getOrCreatePeerSession(remoteUid: String): PeerSession? {
        peers[remoteUid]?.let { return it }
        if (peers.size >= MAX_GROUP_MESH_PARTICIPANTS - 1) return null
        val (pcf, track) = ensureFactoryAndTrack() ?: return null
        val rtcConfig = PeerConnection.RTCConfiguration(buildIceServers()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }

        val pc = pcf.createPeerConnection(
            rtcConfig,
            object : PeerConnection.Observer {
                override fun onSignalingChange(newState: PeerConnection.SignalingState?) = Unit

                override fun onIceConnectionChange(newState: PeerConnection.IceConnectionState?) {
                    if (newState != null) {
                        peerStates[remoteUid] = newState
                        recomputeCombinedState()
                    }
                }

                override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
                override fun onIceGatheringChange(newState: PeerConnection.IceGatheringState?) = Unit
                override fun onIceCandidate(candidate: IceCandidate?) {
                    if (candidate != null && !isDisposed) {
                        onSendIceCandidate(remoteUid, candidate)
                    }
                }

                override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>?) = Unit
                override fun onAddStream(stream: MediaStream?) = Unit
                override fun onRemoveStream(stream: MediaStream?) = Unit
                override fun onDataChannel(dataChannel: DataChannel?) = Unit
                override fun onRenegotiationNeeded() = Unit
                override fun onAddTrack(receiver: RtpReceiver?, mediaStreams: Array<out MediaStream>?) {
                    val audio = receiver?.track() as? AudioTrack
                    audio?.apply {
                        setEnabled(true)
                        setVolume(1.0)
                    }
                }
            },
        ) ?: return null

        pc.addTrack(track, listOf("faizo_mesh_stream_$localUid"))
        val session = PeerSession(remoteUid = remoteUid, pc = pc)
        peers[remoteUid] = session
        return session
    }

    private fun createAndSendOffer(session: PeerSession) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        session.pc.createOffer(
            object : SimpleSdpObserver() {
                override fun onCreateSuccess(desc: SessionDescription?) {
                    if (desc == null || isDisposed) return
                    runOnWorker {
                        val current = peers[session.remoteUid] ?: return@runOnWorker
                        current.pc.setLocalDescription(
                            object : SimpleSdpObserver() {
                                override fun onSetSuccess() {
                                    if (!isDisposed) onSendSignal(session.remoteUid, "offer", desc.description)
                                }
                            },
                            desc,
                        )
                    }
                }
            },
            constraints,
        )
    }

    private fun createAndSendAnswer(session: PeerSession) {
        val constraints = MediaConstraints().apply {
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"))
            mandatory.add(MediaConstraints.KeyValuePair("OfferToReceiveVideo", "false"))
        }
        session.pc.createAnswer(
            object : SimpleSdpObserver() {
                override fun onCreateSuccess(desc: SessionDescription?) {
                    if (desc == null || isDisposed) return
                    runOnWorker {
                        val current = peers[session.remoteUid] ?: return@runOnWorker
                        current.pc.setLocalDescription(
                            object : SimpleSdpObserver() {
                                override fun onSetSuccess() {
                                    if (!isDisposed) onSendSignal(session.remoteUid, "answer", desc.description)
                                }
                            },
                            desc,
                        )
                    }
                }
            },
            constraints,
        )
    }

    private fun flushPendingCandidates(session: PeerSession) {
        session.isRemoteDescriptionSet = true
        session.pendingRemoteCandidates.forEach { session.pc.addIceCandidate(it) }
        session.pendingRemoteCandidates.clear()
    }

    private fun recomputeCombinedState() {
        val connected = peerStates.filterValues {
            it == PeerConnection.IceConnectionState.CONNECTED ||
                it == PeerConnection.IceConnectionState.COMPLETED
        }.keys.toSet()
        _connectedPeerUids.value = connected

        val values = peerStates.values
        _combinedIceState.value = when {
            values.any { it == PeerConnection.IceConnectionState.CONNECTED || it == PeerConnection.IceConnectionState.COMPLETED } ->
                PeerConnection.IceConnectionState.CONNECTED
            values.any { it == PeerConnection.IceConnectionState.CHECKING } ->
                PeerConnection.IceConnectionState.CHECKING
            values.any { it == PeerConnection.IceConnectionState.DISCONNECTED } ->
                PeerConnection.IceConnectionState.DISCONNECTED
            values.isNotEmpty() && values.all { it == PeerConnection.IceConnectionState.FAILED } ->
                PeerConnection.IceConnectionState.FAILED
            else -> null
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

        /**
         * Deterministic glare avoidance: lexicographically smaller UID initiates offer.
         */
        fun shouldInitiateOffer(localUid: String, remoteUid: String): Boolean {
            return localUid.isNotBlank() && remoteUid.isNotBlank() && localUid < remoteUid
        }

        /**
         * Enforces max 4-participant audio mesh cap (local user + up to 3 remote peers).
         */
        fun filterEligibleMeshPeers(joinedUids: List<String>, localUid: String): List<String> {
            return joinedUids
                .asSequence()
                .filter { it.isNotBlank() && it != localUid }
                .distinct()
                .take(MAX_GROUP_MESH_PARTICIPANTS - 1)
                .toList()
        }
    }
}
