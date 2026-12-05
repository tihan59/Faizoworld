package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.media.ChatFileMetadataReader
import com.example.data.media.ChatImageCodec
import com.example.data.media.ChatStorageHelper
import com.example.data.media.FaizoCallForegroundService
import com.example.data.media.PendingUploadsStore
import com.example.data.media.WebRtcMeshCallClient
import com.example.data.media.WebRtcVoiceCallClient
import com.example.data.model.BanglishAssistResult
import com.example.data.model.ChatMessage
import com.example.data.model.ChatMood
import com.example.data.model.ContactEntry
import com.example.data.model.Conversation
import com.example.data.model.MAX_GROUP_MESH_PARTICIPANTS
import com.example.data.model.MessageType
import com.example.data.model.PendingMediaUpload
import com.example.data.model.ReportReason
import com.example.data.model.SmartReplyLanguage
import com.example.data.model.SmartReplyPair
import com.example.data.model.UiState
import com.example.data.model.UserPresence
import com.example.data.model.VoiceCallSession
import com.example.data.repository.AiChatHelperRepository
import com.example.data.repository.FaizoRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.webrtc.EglBase
import org.webrtc.PeerConnection
import org.webrtc.VideoTrack
import java.util.Collections
import java.util.UUID

private const val MESSAGE_PAGE_STEP = 50

@OptIn(ExperimentalCoroutinesApi::class)
class ChatDetailViewModel(
    private val repository: FaizoRepository,
    private val aiHelper: AiChatHelperRepository,
    private val conversationId: String,
    private val currentUserId: String,
    private val appContext: Context? = null,
) : ViewModel() {

    private val pendingStore = appContext?.let { PendingUploadsStore(it) }
    private val inFlightLocalIds = Collections.synchronizedSet(mutableSetOf<String>())
    private val autoRetriedFailureIds = Collections.synchronizedSet(mutableSetOf<String>())

    private val _retryTrigger = MutableStateFlow(0)
    private val _messagePageLimit = MutableStateFlow(MESSAGE_PAGE_STEP)
    private val _deletingMessageIds = MutableStateFlow<Set<String>>(emptySet())

    val conversationState: StateFlow<UiState<Conversation?>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeConversation(conversationId, currentUserId)
                    .map<Conversation?, UiState<Conversation?>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        emit(UiState.Error(friendlyFirestoreMessage(root, "Failed to load conversation")))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    private val allObservedMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeMessages(conversationId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        emit(UiState.Error(friendlyFirestoreMessage(root, "Failed to observe messages")))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val visibleMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(allObservedMessagesState, conversationState, _deletingMessageIds) { rawState, convState, deletingIds ->
            val clearedMillis = (convState as? UiState.Success)?.data?.clearedAtMillisFor(currentUserId)
            when (rawState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> rawState
                is UiState.Success -> {
                    val afterClear = filterVisibleAfterClear(rawState.data, clearedMillis)
                    val filtered = if (deletingIds.isEmpty()) afterClear else afterClear.filterNot { it.id in deletingIds }
                    UiState.Success(filtered)
                }
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        combine(visibleMessagesState, _messagePageLimit) { rawState, limit ->
            when (rawState) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> rawState
                is UiState.Success -> UiState.Success(sliceMessagesPage(rawState.data, limit))
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val hasMoreOlderMessages: StateFlow<Boolean> =
        combine(visibleMessagesState, _messagePageLimit) { rawState, limit ->
            rawState is UiState.Success && rawState.data.size > limit
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = false,
        )

    val activeCallState: StateFlow<VoiceCallSession?> =
        _retryTrigger
            .flatMapLatest {
                repository.observeActiveCalls(conversationId, currentUserId)
                    .map { calls -> calls.firstOrNull() }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(null)
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null,
            )

    val peerPresenceMap: StateFlow<Map<String, UserPresence?>> =
        conversationState
            .map { state ->
                if (state is UiState.Success && state.data != null) {
                    state.data.memberUids
                        .filter { it != currentUserId && it.isNotBlank() }
                        .distinct()
                } else {
                    emptyList()
                }
            }
            .distinctUntilChanged()
            .flatMapLatest { peerUids ->
                repository.observePresenceMap(peerUids)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyMap(),
            )

    val savedContacts: StateFlow<List<ContactEntry>> =
        repository.observeContacts(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
    val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _isGroupSaving = MutableStateFlow(false)
    val isGroupSaving: StateFlow<Boolean> = _isGroupSaving.asStateFlow()

    private val _pendingUploads = MutableStateFlow<List<PendingMediaUpload>>(emptyList())
    val pendingUploads: StateFlow<List<PendingMediaUpload>> = _pendingUploads.asStateFlow()

    private val _isSubmittingReport = MutableStateFlow(false)
    val isSubmittingReport: StateFlow<Boolean> = _isSubmittingReport.asStateFlow()

    private val _actionNotice = MutableStateFlow<String?>(null)
    val actionNotice: StateFlow<String?> = _actionNotice.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _translations = MutableStateFlow<Map<String, String>>(emptyMap())
    val translations: StateFlow<Map<String, String>> = _translations.asStateFlow()

    private val _translatingIds = MutableStateFlow<Set<String>>(emptySet())
    val translatingIds: StateFlow<Set<String>> = _translatingIds.asStateFlow()

    private val _smartReplyState = MutableStateFlow<UiState<List<SmartReplyPair>>?>(null)
    val smartReplyState: StateFlow<UiState<List<SmartReplyPair>>?> = _smartReplyState.asStateFlow()

    private val _smartReplyLanguageFilter = MutableStateFlow<SmartReplyLanguage?>(null)
    val smartReplyLanguageFilter: StateFlow<SmartReplyLanguage?> = _smartReplyLanguageFilter.asStateFlow()

    private var lastSmartReplyContextKey: String? = null
    private var smartReplyJob: Job? = null

    private val _banglishAssist = MutableStateFlow<BanglishAssistResult?>(null)
    val banglishAssist: StateFlow<BanglishAssistResult?> = _banglishAssist.asStateFlow()

    private val _isAssistingBanglish = MutableStateFlow(false)
    val isAssistingBanglish: StateFlow<Boolean> = _isAssistingBanglish.asStateFlow()

    private val _isDetectingMood = MutableStateFlow(false)
    val isDetectingMood: StateFlow<Boolean> = _isDetectingMood.asStateFlow()

    private val _replyAnchor = MutableStateFlow<ChatMessage?>(null)
    val replyAnchor: StateFlow<ChatMessage?> = _replyAnchor.asStateFlow()

    private val _isTempNoteSelected = MutableStateFlow(false)
    val isTempNoteSelected: StateFlow<Boolean> = _isTempNoteSelected.asStateFlow()

    private val _tempNoteTtlSeconds = MutableStateFlow(300L)
    val tempNoteTtlSeconds: StateFlow<Long> = _tempNoteTtlSeconds.asStateFlow()

    private val _callIceState = MutableStateFlow<PeerConnection.IceConnectionState?>(null)
    val callIceState: StateFlow<PeerConnection.IceConnectionState?> = _callIceState.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _isCameraEnabled = MutableStateFlow(true)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private val _isFrontCamera = MutableStateFlow(true)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _activeCallEglContext = MutableStateFlow<EglBase.Context?>(null)
    val activeCallEglContext: StateFlow<EglBase.Context?> = _activeCallEglContext.asStateFlow()

    private val _isStartingCall = MutableStateFlow(false)
    val isStartingCall: StateFlow<Boolean> = _isStartingCall.asStateFlow()

    private val _connectedMeshPeerUids = MutableStateFlow<Set<String>>(emptySet())
    val connectedMeshPeerUids: StateFlow<Set<String>> = _connectedMeshPeerUids.asStateFlow()

    private var webRtcClient: WebRtcVoiceCallClient? = null
    private var meshClient: WebRtcMeshCallClient? = null
    private var activeSessionCallId: String? = null
    private var webRtcRole: String? = null
    private var lastAppliedAnswerSdp: String? = null
    private var lastConsumedOfferSdp: String? = null
    private var iceRestartAttemptCount: Int = 0
    private var iceCandidatesJob: Job? = null
    private var iceStateJob: Job? = null
    private var webRtcErrorJob: Job? = null
    private var localVideoJob: Job? = null
    private var remoteVideoJob: Job? = null
    private var eglContextJob: Job? = null
    private var cameraEnabledJob: Job? = null
    private var frontCameraJob: Job? = null
    private var meshSignalsJob: Job? = null
    private var meshPeerUidsJob: Job? = null

    private var isLocallyTyping: Boolean = false
    private var lastTypingSyncMillis: Long = 0L
    private var typingAutoClearJob: Job? = null

    init {
        if (pendingStore != null) {
            viewModelScope.launch {
                val saved = withContext(Dispatchers.IO) {
                    pendingStore.load(currentUserId, conversationId)
                }
                if (saved.isNotEmpty()) {
                    val visibleIds = (visibleMessagesState.value as? UiState.Success)
                        ?.data
                        ?.mapTo(HashSet()) { it.id }
                        .orEmpty()
                    val alreadySynced = saved.filter { it.localId in visibleIds }
                    val existingIds = _pendingUploads.value.mapTo(HashSet()) { it.localId }
                    val recovered = recoverLoadedPendingUploads(
                        saved = saved,
                        visibleMessageIds = visibleIds,
                        inFlightIds = inFlightLocalIds,
                        existingIds = existingIds,
                    )
                    if (recovered.isNotEmpty()) {
                        _pendingUploads.value = _pendingUploads.value + recovered
                    }
                    if (alreadySynced.isNotEmpty()) {
                        val remaining = (_pendingUploads.value).filterNot { it.localId in visibleIds }
                        CoroutineScope(NonCancellable + Dispatchers.IO).launch {
                            alreadySynced.forEach { pendingStore.cleanupBlobsForItem(it.localId) }
                            pendingStore.save(currentUserId, conversationId, remaining)
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            visibleMessagesState.collect { state ->
                val messages = (state as? UiState.Success)?.data ?: return@collect
                val visibleIds = messages.mapTo(HashSet()) { it.id }
                val currentPending = _pendingUploads.value
                val syncedItems = currentPending.filter { it.localId in visibleIds }
                if (syncedItems.isNotEmpty()) {
                    val remaining = currentPending.filterNot { it.localId in visibleIds }
                    _pendingUploads.value = remaining
                    val store = pendingStore
                    if (store != null) {
                        CoroutineScope(NonCancellable + Dispatchers.IO).launch {
                            syncedItems.forEach { store.cleanupBlobsForItem(it.localId) }
                            store.save(currentUserId, conversationId, remaining)
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            activeCallState.collect { call ->
                if (call == null || !call.isActive()) {
                    if (activeSessionCallId != null) {
                        cleanupWebRtc()
                    }
                    return@collect
                }
                if (call.id != activeSessionCallId) return@collect

                val activeMesh = meshClient
                if (activeMesh != null) {
                    activeMesh.syncParticipants(call.activeParticipantUids())
                    activeMesh.setMuted(currentUserId in call.mutedUids)
                    return@collect
                }

                val client = webRtcClient ?: return@collect
                client.setMuted(currentUserId in call.mutedUids)

                val answerSdp = call.answerSdp
                if (webRtcRole == "caller" &&
                    !answerSdp.isNullOrBlank() &&
                    lastAppliedAnswerSdp != answerSdp
                ) {
                    lastAppliedAnswerSdp = answerSdp
                    client.applyRemoteAnswer(answerSdp)
                } else {
                    val offerSdp = call.offerSdp
                    if (webRtcRole == "callee" &&
                        !offerSdp.isNullOrBlank() &&
                        lastConsumedOfferSdp != offerSdp
                    ) {
                        lastConsumedOfferSdp = offerSdp
                        startCalleeAnswerFlow(client, call, offerSdp)
                    }
                }
            }
        }
    }

    fun loadOlderMessages() {
        _messagePageLimit.value += MESSAGE_PAGE_STEP
    }

    fun ensureMessageVisible(messageId: String) {
        val visible = (visibleMessagesState.value as? UiState.Success)?.data ?: return
        val index = visible.indexOfFirst { it.id == messageId }
        if (index >= 0) {
            val neededFromEnd = visible.size - index
            if (neededFromEnd > _messagePageLimit.value) {
                _messagePageLimit.value = neededFromEnd + 10
            }
        }
    }

    fun updateComposerText(text: String) {
        val clipped = text.take(1000)
        _composerText.value = clipped
        syncTypingForDraft(clipped)
    }

    fun clearTypingStatus() {
        typingAutoClearJob?.cancel()
        typingAutoClearJob = null
        val wasTyping = isLocallyTyping
        isLocallyTyping = false
        lastTypingSyncMillis = 0L
        if (wasTyping) {
            CoroutineScope(NonCancellable + Dispatchers.IO).launch {
                repository.updateTypingStatus(conversationId, isTyping = false)
            }
        }
    }

    private fun syncTypingForDraft(draft: String) {
        if (draft.isBlank() || _editingMessage.value != null) {
            clearTypingStatus()
            return
        }

        val now = System.currentTimeMillis()
        if (!isLocallyTyping || (now - lastTypingSyncMillis) >= 3_500L) {
            isLocallyTyping = true
            lastTypingSyncMillis = now
            viewModelScope.launch {
                repository.updateTypingStatus(conversationId, isTyping = true)
            }
        }

        typingAutoClearJob?.cancel()
        typingAutoClearJob = viewModelScope.launch {
            delay(4_500L)
            clearTypingStatus()
        }
    }

    override fun onCleared() {
        clearTypingStatus()
        cleanupWebRtc()
        super.onCleared()
    }

    fun clearError() {
        _actionError.value = null
    }

    fun setActionError(message: String) {
        _actionError.value = message
    }

    fun clearActionNotice() {
        _actionNotice.value = null
    }

    fun setActionNotice(message: String) {
        _actionNotice.value = message
    }

    fun retry() {
        _retryTrigger.value += 1
    }

    fun setReplyAnchor(message: ChatMessage?) {
        if (message != null) {
            _editingMessage.value = null
        }
        _replyAnchor.value = message
    }

    fun startEditingMessage(message: ChatMessage) {
        if (!message.canEdit(currentUserId)) return
        _replyAnchor.value = null
        _banglishAssist.value = null
        _editingMessage.value = message
        _composerText.value = message.text
    }

    fun cancelEditingMessage() {
        _editingMessage.value = null
        _composerText.value = ""
    }

    fun setTempNoteSelected(enabled: Boolean) {
        _isTempNoteSelected.value = enabled
    }

    fun setTempNoteTtlSeconds(seconds: Long) {
        _tempNoteTtlSeconds.value = seconds.coerceIn(30L, 3600L)
    }

    fun clearBanglishAssist() {
        _banglishAssist.value = null
    }

    fun markReadIfNeeded(conversation: Conversation) {
        val lastMsgMillis = conversation.lastMessageAt?.toDate()?.time ?: 0L
        val myLastReadMillis = conversation.lastReadAt[currentUserId]?.toDate()?.time ?: 0L
        if (conversation.unreadFor(currentUserId) > 0 || (lastMsgMillis > 0L && myLastReadMillis < lastMsgMillis)) {
            viewModelScope.launch {
                repository.markConversationRead(conversation)
            }
        }
    }

    fun sendMessage(
        conversation: Conversation,
        senderName: String,
        overrideText: String? = null,
        forceTemporaryNote: Boolean = false,
    ) {
        val targetEdit = _editingMessage.value
        if (targetEdit != null && overrideText == null) {
            saveEditedMessage(conversation, targetEdit)
            return
        }

        val textToSend = (overrideText ?: _composerText.value).trim()
        if (textToSend.isBlank()) return

        val useTempNote = forceTemporaryNote || _isTempNoteSelected.value
        val type = if (useTempNote) MessageType.TEMP_NOTE else MessageType.TEXT
        val ttl = if (useTempNote) _tempNoteTtlSeconds.value else null
        val anchor = _replyAnchor.value

        typingAutoClearJob?.cancel()
        typingAutoClearJob = null
        isLocallyTyping = false
        lastTypingSyncMillis = 0L

        if (overrideText == null) {
            _composerText.value = ""
        }
        _replyAnchor.value = null
        _banglishAssist.value = null
        smartReplyJob?.cancel()
        _smartReplyState.value = null
        lastSmartReplyContextKey = null

        val item = PendingMediaUpload(
            localId = UUID.randomUUID().toString(),
            messageType = type,
            displayName = textToSend.take(80),
            rawText = textToSend,
            ttlSeconds = ttl,
            replyToMessageId = anchor?.id?.take(128)?.ifBlank { null },
            replyToSenderName = anchor?.senderName?.take(50)?.ifBlank { null },
            replyToSnippet = anchor?.text?.take(160)?.ifBlank { null },
            progress = 0.35f,
        )
        enqueueAndRunUpload(null, item, conversation, senderName, anchor)
    }

    private fun saveEditedMessage(
        conversation: Conversation,
        targetMessage: ChatMessage,
    ) {
        val newText = _composerText.value.trim()
        if (newText.isBlank() || _isSending.value) return
        if (newText == targetMessage.text.trim()) {
            cancelEditingMessage()
            return
        }

        viewModelScope.launch {
            _isSending.value = true
            _actionError.value = null
            val result = repository.editMessage(conversation, targetMessage, newText)
            _isSending.value = false
            result.onSuccess {
                _editingMessage.value = null
                _composerText.value = ""
                _banglishAssist.value = null
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not edit message.")
            }
        }
    }

    fun forwardMessage(
        sourceMessage: ChatMessage,
        targetConversation: Conversation,
        senderName: String,
        onDone: () -> Unit = {},
    ) {
        if (_isSending.value) return
        viewModelScope.launch {
            _isSending.value = true
            _actionError.value = null
            val result = repository.forwardMessage(
                sourceMessage = sourceMessage,
                targetConversation = targetConversation,
                senderName = senderName,
            )
            _isSending.value = false
            result.onSuccess {
                onDone()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not forward message.")
            }
        }
    }

    fun sendPhotoMessage(
        context: Context,
        uri: Uri,
        conversation: Conversation,
        senderName: String,
        caption: String = "",
    ) {
        val anchor = _replyAnchor.value
        val appCtx = context.applicationContext
        _composerText.value = ""
        _replyAnchor.value = null
        val localId = UUID.randomUUID().toString()
        val initialItem = PendingMediaUpload(
            localId = localId,
            messageType = MessageType.IMAGE,
            displayName = "Photo",
            caption = caption.trim(),
            uriString = uri.toString(),
            replyToMessageId = anchor?.id?.take(128)?.ifBlank { null },
            replyToSenderName = anchor?.senderName?.take(50)?.ifBlank { null },
            replyToSnippet = anchor?.text?.take(160)?.ifBlank { null },
            progress = 0.08f,
        )
        enqueueAndRunUpload(appCtx, initialItem, conversation, senderName, anchor)
    }

    fun sendVoiceNote(
        conversation: Conversation,
        senderName: String,
        base64Audio: String,
        durationSec: Long,
        context: Context? = null,
    ) {
        val anchor = _replyAnchor.value
        val formatted = String.format("%d:%02d", durationSec / 60L, durationSec % 60L)
        val item = PendingMediaUpload(
            localId = UUID.randomUUID().toString(),
            messageType = MessageType.VOICE,
            displayName = "Voice note ($formatted)",
            base64Fallback = base64Audio,
            durationSec = durationSec.coerceIn(1L, 90L),
            replyToMessageId = anchor?.id?.take(128)?.ifBlank { null },
            replyToSenderName = anchor?.senderName?.take(50)?.ifBlank { null },
            replyToSnippet = anchor?.text?.take(160)?.ifBlank { null },
            progress = 0.15f,
        )
        _replyAnchor.value = null
        enqueueAndRunUpload(context?.applicationContext, item, conversation, senderName, anchor)
    }

    fun sendVideoMessage(
        context: Context,
        uri: Uri,
        conversation: Conversation,
        senderName: String,
        caption: String = "",
    ) {
        val anchor = _replyAnchor.value
        val appCtx = context.applicationContext
        val localId = UUID.randomUUID().toString()
        val item = PendingMediaUpload(
            localId = localId,
            messageType = MessageType.VIDEO,
            displayName = "Video",
            caption = caption.trim(),
            uriString = uri.toString(),
            replyToMessageId = anchor?.id?.take(128)?.ifBlank { null },
            replyToSenderName = anchor?.senderName?.take(50)?.ifBlank { null },
            replyToSnippet = anchor?.text?.take(160)?.ifBlank { null },
            progress = 0.04f,
        )
        _composerText.value = ""
        _replyAnchor.value = null
        enqueueAndRunUpload(appCtx, item, conversation, senderName, anchor)
    }

    fun sendDocumentMessage(
        context: Context,
        uri: Uri,
        conversation: Conversation,
        senderName: String,
    ) {
        val anchor = _replyAnchor.value
        val appCtx = context.applicationContext
        val localId = UUID.randomUUID().toString()
        val item = PendingMediaUpload(
            localId = localId,
            messageType = MessageType.FILE,
            displayName = "Document",
            uriString = uri.toString(),
            replyToMessageId = anchor?.id?.take(128)?.ifBlank { null },
            replyToSenderName = anchor?.senderName?.take(50)?.ifBlank { null },
            replyToSnippet = anchor?.text?.take(160)?.ifBlank { null },
            progress = 0.04f,
        )
        _replyAnchor.value = null
        enqueueAndRunUpload(appCtx, item, conversation, senderName, anchor)
    }

    fun retryPendingUpload(
        context: Context,
        conversation: Conversation,
        senderName: String,
        localId: String,
    ) {
        autoRetriedFailureIds.remove(localId)
        if (localId in inFlightLocalIds) return
        val existing = _pendingUploads.value.firstOrNull { it.localId == localId } ?: return
        val reset = existing.copy(progress = 0.05f, isFailed = false, errorMessage = null)
        enqueueAndRunUpload(context.applicationContext, reset, conversation, senderName, null)
    }

    fun resetAutoRetryGate() {
        autoRetriedFailureIds.clear()
    }

    fun retryAllPendingUploads(
        context: Context,
        conversation: Conversation,
        senderName: String,
    ) {
        val candidates = _pendingUploads.value.filter {
            it.isFailed && it.localId !in inFlightLocalIds && it.localId !in autoRetriedFailureIds
        }
        if (candidates.isEmpty()) return
        candidates.forEach { existing ->
            autoRetriedFailureIds.add(existing.localId)
            val reset = existing.copy(progress = 0.05f, isFailed = false, errorMessage = null)
            enqueueAndRunUpload(context.applicationContext, reset, conversation, senderName, null)
        }
    }

    fun cancelPendingUpload(localId: String) {
        autoRetriedFailureIds.remove(localId)
        val updated = _pendingUploads.value.filterNot { it.localId == localId }
        _pendingUploads.value = updated
        persistPendingQueueAsync(updated, removedLocalId = localId)
    }

    private fun persistPendingQueueAsync(items: List<PendingMediaUpload>, removedLocalId: String? = null) {
        val store = pendingStore ?: return
        CoroutineScope(NonCancellable + Dispatchers.IO).launch {
            if (removedLocalId != null) {
                store.cleanupBlobsForItem(removedLocalId)
            }
            store.save(currentUserId, conversationId, items)
        }
    }

    private fun upsertPendingUpload(item: PendingMediaUpload) {
        val list = _pendingUploads.value.toMutableList()
        val idx = list.indexOfFirst { it.localId == item.localId }
        if (idx >= 0) list[idx] = item else list.add(item)
        _pendingUploads.value = list
    }

    private fun updatePendingProgress(localId: String, progress: Float) {
        _pendingUploads.value = _pendingUploads.value.map {
            if (it.localId == localId) it.copy(progress = progress.coerceIn(0f, 1f), isFailed = false, errorMessage = null)
            else it
        }
    }

    private fun markPendingFailed(localId: String, errorMsg: String, cachedBase64: String? = null) {
        val updated = _pendingUploads.value.map {
            if (it.localId == localId) {
                it.copy(
                    isFailed = true,
                    errorMessage = errorMsg,
                    base64Fallback = cachedBase64 ?: it.base64Fallback,
                )
            } else {
                it
            }
        }
        _pendingUploads.value = updated
        persistPendingQueueAsync(updated)
    }

    private fun enqueueAndRunUpload(
        contextParam: Context?,
        item: PendingMediaUpload,
        conversation: Conversation,
        senderName: String,
        anchor: ChatMessage?,
    ) {
        if (!inFlightLocalIds.add(item.localId)) return
        upsertPendingUpload(item)
        val effectiveContext = (contextParam ?: appContext)?.applicationContext
        val resolvedAnchor = anchor ?: item.replyToMessageId?.let { id ->
            ChatMessage(
                id = id,
                senderName = item.replyToSenderName.orEmpty(),
                text = item.replyToSnippet.orEmpty(),
            )
        }
        viewModelScope.launch {
            try {
                _actionError.value = null
                val durableItem = if (pendingStore != null) {
                    val prepared = withContext(Dispatchers.IO) {
                        pendingStore.prepareItemForPersistence(item)
                    }
                    if (prepared != item) {
                        upsertPendingUpload(prepared)
                    }
                    persistPendingQueueAsync(_pendingUploads.value)
                    prepared
                } else {
                    item
                }

                when (durableItem.messageType) {
                    MessageType.TEXT, MessageType.TEMP_NOTE -> {
                        val text = durableItem.rawText.ifBlank { durableItem.displayName }.trim()
                        if (text.isBlank()) {
                            cancelPendingUpload(durableItem.localId)
                            return@launch
                        }
                        val result = repository.sendMessage(
                            conversation = conversation,
                            senderName = senderName,
                            rawText = text,
                            messageType = durableItem.messageType,
                            replyToMessage = resolvedAnchor,
                            ttlSeconds = durableItem.ttlSeconds,
                            clientMessageId = durableItem.localId,
                        )
                        result.onSuccess {
                            cancelPendingUpload(durableItem.localId)
                        }.onFailure { err ->
                            markPendingFailed(
                                localId = durableItem.localId,
                                errorMsg = friendlyFirestoreMessage(err, "Message not sent. Tap Retry."),
                            )
                        }
                    }

                    MessageType.IMAGE -> {
                        val base64 = durableItem.base64Fallback ?: run {
                            val ctx = effectiveContext ?: return@launch
                            val uri = durableItem.uriString?.let { Uri.parse(it) } ?: return@launch
                            updatePendingProgress(durableItem.localId, 0.2f)
                            ChatImageCodec.compressUriToBase64(ctx, uri).getOrElse { err ->
                                markPendingFailed(durableItem.localId, err.localizedMessage ?: "Failed to prepare photo.")
                                return@launch
                            }
                        }
                        updatePendingProgress(durableItem.localId, 0.55f)
                        val finalMediaData = ChatStorageHelper.uploadImageOrFallback(
                            path = "chat_media/images/${conversation.id}/${System.currentTimeMillis()}.jpg",
                            compressedBase64 = base64,
                        )
                        updatePendingProgress(durableItem.localId, 0.85f)
                        val text = durableItem.caption.ifBlank { "Shared a photo" }
                        val result = repository.sendMessage(
                            conversation = conversation,
                            senderName = senderName,
                            rawText = text,
                            messageType = MessageType.IMAGE,
                            mediaData = finalMediaData,
                            replyToMessage = resolvedAnchor,
                            clientMessageId = durableItem.localId,
                        )
                        result.onSuccess {
                            cancelPendingUpload(durableItem.localId)
                        }.onFailure { err ->
                            markPendingFailed(
                                localId = durableItem.localId,
                                errorMsg = friendlyFirestoreMessage(err, "Could not send photo."),
                                cachedBase64 = base64,
                            )
                        }
                    }

                    MessageType.VOICE -> {
                        val base64Audio = durableItem.base64Fallback ?: return@launch
                        val dur = (durableItem.durationSec ?: 1L).coerceIn(1L, 90L)
                        updatePendingProgress(durableItem.localId, 0.45f)
                        val finalMediaData = ChatStorageHelper.uploadVoiceOrFallback(
                            path = "chat_media/voice/${conversation.id}/${System.currentTimeMillis()}.m4a",
                            base64Audio = base64Audio,
                        )
                        updatePendingProgress(durableItem.localId, 0.85f)
                        val result = repository.sendMessage(
                            conversation = conversation,
                            senderName = senderName,
                            rawText = durableItem.displayName,
                            messageType = MessageType.VOICE,
                            mediaData = finalMediaData,
                            mediaDurationSec = dur,
                            replyToMessage = resolvedAnchor,
                            clientMessageId = durableItem.localId,
                        )
                        result.onSuccess {
                            cancelPendingUpload(durableItem.localId)
                        }.onFailure { err ->
                            markPendingFailed(
                                localId = durableItem.localId,
                                errorMsg = friendlyFirestoreMessage(err, "Failed to send voice note."),
                                cachedBase64 = base64Audio,
                            )
                        }
                    }

                    MessageType.VIDEO -> {
                        val ctx = effectiveContext ?: return@launch
                        val uri = durableItem.uriString?.let { Uri.parse(it) } ?: return@launch
                        val meta = withContext(Dispatchers.IO) {
                            ChatFileMetadataReader.readMeta(ctx, uri, isVideo = true)
                        }
                        val safeName = meta.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
                        val uploadResult = ChatStorageHelper.uploadUriFile(
                            context = ctx,
                            uri = uri,
                            path = "chat_media/videos/${conversation.id}/${System.currentTimeMillis()}_$safeName",
                            contentType = meta.mimeType.ifBlank { "video/mp4" },
                            onProgress = { pct -> updatePendingProgress(durableItem.localId, pct * 0.9f) },
                        )
                        val downloadUrl = uploadResult.getOrElse { err ->
                            markPendingFailed(durableItem.localId, err.localizedMessage ?: "Could not upload video.")
                            return@launch
                        }
                        updatePendingProgress(durableItem.localId, 0.94f)
                        val bodyText = durableItem.caption.ifBlank { meta.displayName }
                        val result = repository.sendMessage(
                            conversation = conversation,
                            senderName = senderName,
                            rawText = bodyText,
                            messageType = MessageType.VIDEO,
                            mediaData = downloadUrl,
                            mediaDurationSec = meta.durationSec,
                            fileName = meta.displayName,
                            fileSizeBytes = meta.sizeBytes,
                            replyToMessage = resolvedAnchor,
                            clientMessageId = durableItem.localId,
                        )
                        result.onSuccess {
                            cancelPendingUpload(durableItem.localId)
                        }.onFailure { err ->
                            markPendingFailed(durableItem.localId, friendlyFirestoreMessage(err, "Could not send video."))
                        }
                    }

                    MessageType.FILE -> {
                        val ctx = effectiveContext ?: return@launch
                        val uri = durableItem.uriString?.let { Uri.parse(it) } ?: return@launch
                        val meta = withContext(Dispatchers.IO) {
                            ChatFileMetadataReader.readMeta(ctx, uri, isVideo = false)
                        }
                        val safeName = meta.displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(80)
                        val uploadResult = ChatStorageHelper.uploadUriFile(
                            context = ctx,
                            uri = uri,
                            path = "chat_media/files/${conversation.id}/${System.currentTimeMillis()}_$safeName",
                            contentType = meta.mimeType.ifBlank { "application/pdf" },
                            onProgress = { pct -> updatePendingProgress(durableItem.localId, pct * 0.9f) },
                        )
                        val downloadUrl = uploadResult.getOrElse { err ->
                            markPendingFailed(durableItem.localId, err.localizedMessage ?: "Could not upload file.")
                            return@launch
                        }
                        updatePendingProgress(durableItem.localId, 0.94f)
                        val result = repository.sendMessage(
                            conversation = conversation,
                            senderName = senderName,
                            rawText = meta.displayName,
                            messageType = MessageType.FILE,
                            mediaData = downloadUrl,
                            fileName = meta.displayName,
                            fileSizeBytes = meta.sizeBytes,
                            replyToMessage = resolvedAnchor,
                            clientMessageId = durableItem.localId,
                        )
                        result.onSuccess {
                            cancelPendingUpload(durableItem.localId)
                        }.onFailure { err ->
                            markPendingFailed(durableItem.localId, friendlyFirestoreMessage(err, "Could not send document."))
                        }
                    }

                    else -> cancelPendingUpload(durableItem.localId)
                }
            } finally {
                inFlightLocalIds.remove(item.localId)
            }
        }
    }

    fun deleteMessage(
        conversation: Conversation,
        message: ChatMessage,
    ) {
        if (!message.canDelete(currentUserId)) return
        val visible = (visibleMessagesState.value as? UiState.Success)?.data.orEmpty()
        val index = visible.indexOfFirst { it.id == message.id }
        val isLatest = index >= 0 && index == visible.lastIndex
        val previousMsg = if (isLatest && index > 0) visible[index - 1] else null

        // Hide immediately in UI so deletion feels instant; rollback if backend rejects
        if (message.id.isNotBlank()) {
            _deletingMessageIds.value = _deletingMessageIds.value + message.id
        }
        if (_editingMessage.value?.id == message.id) cancelEditingMessage()
        if (_replyAnchor.value?.id == message.id) setReplyAnchor(null)

        viewModelScope.launch {
            _actionError.value = null
            val result = repository.deleteMessageAndSyncPreview(
                conversation = conversation,
                message = message,
                isLatestMessage = isLatest,
                fallbackPreviousMessage = previousMsg,
            )
            result.onFailure { err ->
                if (message.id.isNotBlank()) {
                    _deletingMessageIds.value = _deletingMessageIds.value - message.id
                }
                _actionError.value = friendlyFirestoreMessage(err, "Could not delete message.")
            }
        }
    }

    fun clearConversationForMe(
        conversation: Conversation,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _actionError.value = null
            val result = repository.clearConversationForMe(conversation.id)
            result.onSuccess {
                _replyAnchor.value = null
                cancelEditingMessage()
                dismissSmartReplies()
                onDone()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not clear chat history.")
            }
        }
    }

    fun toggleArchiveConversation(
        conversation: Conversation,
        onDone: () -> Unit = {},
    ) {
        val nextArchived = !conversation.isArchivedBy(currentUserId)
        viewModelScope.launch {
            val result = repository.toggleArchiveConversation(conversation.id, nextArchived)
            result.onSuccess {
                onDone()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update archive status.")
            }
        }
    }

    fun toggleMuteConversation(conversation: Conversation) {
        val nextMuted = !conversation.isMutedBy(currentUserId)
        viewModelScope.launch {
            val result = repository.toggleMuteConversation(conversation.id, nextMuted)
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update mute setting.")
            }
        }
    }

    fun setPeerBlocked(
        targetUid: String,
        blocked: Boolean,
        currentBlockedUids: List<String>,
    ) {
        viewModelScope.launch {
            val result = repository.setUserBlocked(targetUid, blocked, currentBlockedUids)
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update block status.")
            }
        }
    }

    fun removeExpiredTempNote(
        conversation: Conversation?,
        message: ChatMessage,
        isLatestMessage: Boolean = false,
        fallbackPreviousMessage: ChatMessage? = null,
    ) {
        if (message.senderId != currentUserId || conversation == null) return
        viewModelScope.launch {
            repository.deleteMessageAndSyncPreview(
                conversation = conversation,
                message = message,
                isLatestMessage = isLatestMessage,
                fallbackPreviousMessage = fallbackPreviousMessage,
            )
        }
    }

    fun setConversationMood(mood: ChatMood) {
        viewModelScope.launch {
            val result = repository.updateConversationMood(conversationId, mood)
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update mood theme.")
            }
        }
    }

    fun detectAndApplyMood(messages: List<ChatMessage>) {
        if (_isDetectingMood.value) return
        viewModelScope.launch {
            _isDetectingMood.value = true
            _actionError.value = null
            val detected = aiHelper.detectConversationMood(messages)
            _isDetectingMood.value = false
            detected.onSuccess { mood ->
                repository.updateConversationMood(conversationId, mood)
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Mood detection unavailable."
            }
        }
    }

    fun pinContextAnchor(message: ChatMessage) {
        viewModelScope.launch {
            val result = repository.updateThreadAnchor(
                conversationId = conversationId,
                anchorMessageId = message.id,
                anchorText = message.text.take(240),
                anchorAuthorName = message.senderName.take(50).ifBlank { "Member" },
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not pin thread anchor.")
            }
        }
    }

    fun clearContextAnchor() {
        viewModelScope.launch {
            val result = repository.updateThreadAnchor(
                conversationId = conversationId,
                anchorMessageId = "",
                anchorText = "",
                anchorAuthorName = "",
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not clear thread anchor.")
            }
        }
    }

    fun toggleReaction(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            val currentEmoji = message.reactions[currentUserId]
            val result = repository.toggleReaction(
                conversationId = conversationId,
                messageId = message.id,
                emoji = emoji,
                currentUserReaction = currentEmoji,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to update reaction.")
            }
        }
    }

    fun sendPollMessage(
        conversation: Conversation,
        senderName: String,
        question: String,
        options: List<String>,
    ) {
        viewModelScope.launch {
            _actionError.value = null
            val result = repository.sendPollMessage(
                conversation = conversation,
                senderName = senderName,
                question = question,
                options = options,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to create poll.")
            }
        }
    }

    fun voteOnPoll(message: ChatMessage, optionIndex: Int?) {
        viewModelScope.launch {
            val result = repository.voteOnPoll(
                conversationId = conversationId,
                message = message,
                optionIndex = optionIndex,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update poll vote.")
            }
        }
    }

    fun sendCountdownMessage(
        conversation: Conversation,
        senderName: String,
        eventTitle: String,
        targetMillis: Long,
        emoji: String,
    ) {
        viewModelScope.launch {
            _actionError.value = null
            val result = repository.sendCountdownMessage(
                conversation = conversation,
                senderName = senderName,
                eventTitle = eventTitle,
                targetMillis = targetMillis,
                emoji = emoji,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to send countdown card.")
            }
        }
    }

    fun sendTicTacToeGame(conversation: Conversation, senderName: String) {
        viewModelScope.launch {
            _actionError.value = null
            val result = repository.sendTicTacToeGame(
                conversation = conversation,
                senderName = senderName,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to start Tic-Tac-Toe game.")
            }
        }
    }

    fun makeTicTacToeMove(message: ChatMessage, cellIndex: Int) {
        viewModelScope.launch {
            val result = repository.makeTicTacToeMove(
                conversationId = conversationId,
                message = message,
                cellIndex = cellIndex,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update game move.")
            }
        }
    }

    fun sendConnectFourGame(conversation: Conversation, senderName: String) {
        viewModelScope.launch {
            _actionError.value = null
            val result = repository.sendConnectFourGame(
                conversation = conversation,
                senderName = senderName,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to start Connect Four.")
            }
        }
    }

    fun makeConnectFourMove(message: ChatMessage, column: Int) {
        viewModelScope.launch {
            val result = repository.makeConnectFourMove(
                conversationId = conversationId,
                message = message,
                column = column,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not drop disc.")
            }
        }
    }

    fun sendRpsGame(conversation: Conversation, senderName: String) {
        viewModelScope.launch {
            _actionError.value = null
            val result = repository.sendRpsGame(
                conversation = conversation,
                senderName = senderName,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to start Rock-Paper-Scissors.")
            }
        }
    }

    fun submitRpsPick(message: ChatMessage, pick: String) {
        viewModelScope.launch {
            val result = repository.submitRpsPick(
                conversationId = conversationId,
                message = message,
                pick = pick,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not lock in choice.")
            }
        }
    }

    fun sendTriviaQuizGame(
        conversation: Conversation,
        senderName: String,
        isBangla: Boolean,
        excludeQuestion: String? = null,
    ) {
        viewModelScope.launch {
            _actionError.value = null
            val q = com.example.ui.components.TriviaQuizBank.pickRandomQuestion(excludeQuestion)
            val result = repository.sendTriviaQuizGame(
                conversation = conversation,
                senderName = senderName,
                question = if (isBangla) q.questionBn else q.questionEn,
                options = if (isBangla) q.optionsBn else q.optionsEn,
                correctIndex = q.correctIndex,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to start Trivia Quiz.")
            }
        }
    }

    fun submitTriviaQuizAnswer(message: ChatMessage, optionIndex: Int) {
        viewModelScope.launch {
            val result = repository.submitTriviaQuizAnswer(
                conversationId = conversationId,
                message = message,
                optionIndex = optionIndex,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not submit quiz answer.")
            }
        }
    }

    fun sendLudoGame(conversation: Conversation, senderName: String) {
        viewModelScope.launch {
            _actionError.value = null
            val result = repository.sendLudoGame(
                conversation = conversation,
                senderName = senderName,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Failed to start Classic Ludo.")
            }
        }
    }

    fun joinLudoSlot(
        messageId: String,
        color: com.example.ui.components.LudoColor,
        playerName: String,
    ) {
        viewModelScope.launch {
            val result = repository.joinLudoSlot(
                conversationId = conversationId,
                messageId = messageId,
                color = color,
                playerName = playerName,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not join Ludo slot.")
            }
        }
    }

    fun startLudoMatch(messageId: String) {
        viewModelScope.launch {
            val result = repository.startLudoMatch(
                conversationId = conversationId,
                messageId = messageId,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not start Ludo match.")
            }
        }
    }

    fun rollLudoDice(messageId: String) {
        viewModelScope.launch {
            val roll = kotlin.random.Random.nextInt(1, 7)
            val result = repository.rollLudoDice(
                conversationId = conversationId,
                messageId = messageId,
                rollValue = roll,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not roll dice.")
            }
        }
    }

    fun moveLudoToken(messageId: String, tokenIndex: Int) {
        viewModelScope.launch {
            val result = repository.moveLudoToken(
                conversationId = conversationId,
                messageId = messageId,
                tokenIndex = tokenIndex,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not move token.")
            }
        }
    }

    fun sendLudoQuickChat(conversation: Conversation, senderName: String, messageText: String) {
        val clean = messageText.trim()
        if (clean.isEmpty()) return
        sendMessage(
            conversation = conversation,
            senderName = senderName,
            overrideText = clean,
        )
    }

    fun toggleMessageStar(message: ChatMessage) {
        viewModelScope.launch {
            val targetStarred = !message.isStarredBy(currentUserId)
            val result = repository.toggleMessageStar(
                conversationId = conversationId,
                messageId = message.id,
                starred = targetStarred,
            )
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update starred message.")
            }
        }
    }

    fun saveMessageToVault(message: ChatMessage, successNotice: String) {
        viewModelScope.launch {
            _actionError.value = null
            val rawContent = buildString {
                if (message.text.isNotBlank()) {
                    append(message.text.trim())
                } else if (!message.fileName.isNullOrBlank()) {
                    append(message.fileName.trim())
                }
            }.ifBlank { "Saved message" }
            val inferredCategory = if (rawContent.contains("http://", ignoreCase = true) ||
                rawContent.contains("https://", ignoreCase = true)
            ) {
                "link"
            } else {
                "note"
            }
            val result = repository.addSavedNote(
                text = rawContent,
                category = inferredCategory,
                sourceSenderName = message.senderName.takeIf { it.isNotBlank() },
            )
            result.onSuccess {
                _actionNotice.value = successNotice
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not save message to Vault.")
            }
        }
    }

    fun submitReport(
        targetUid: String,
        reason: ReportReason,
        details: String,
        message: ChatMessage? = null,
        onSuccess: () -> Unit = {},
    ) {
        if (_isSubmittingReport.value) return
        viewModelScope.launch {
            _isSubmittingReport.value = true
            _actionError.value = null
            val result = repository.submitReport(
                targetUid = targetUid,
                reason = reason,
                details = details,
                conversationId = conversationId,
                messageId = message?.id,
                messageSnippet = message?.text?.take(240),
            )
            _isSubmittingReport.value = false
            result.onSuccess {
                onSuccess()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not submit report.")
            }
        }
    }

    fun translateOrToggleMessage(message: ChatMessage) {
        if (_translations.value.containsKey(message.id)) {
            _translations.value = _translations.value - message.id
            return
        }
        if (_translatingIds.value.contains(message.id)) return

        viewModelScope.launch {
            _translatingIds.value = _translatingIds.value + message.id
            val result = aiHelper.translateMessage(message.text)
            _translatingIds.value = _translatingIds.value - message.id
            result.onSuccess { translated ->
                _translations.value = _translations.value + (message.id to translated)
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Translation unavailable right now."
            }
        }
    }

    fun assistBanglishDraft() {
        val draft = _composerText.value.trim()
        if (draft.isBlank() || _isAssistingBanglish.value) return
        viewModelScope.launch {
            _isAssistingBanglish.value = true
            _actionError.value = null
            val result = aiHelper.assistBanglish(draft)
            _isAssistingBanglish.value = false
            result.onSuccess { assist ->
                _banglishAssist.value = assist
            }.onFailure { err ->
                _actionError.value = err.localizedMessage ?: "Banglish assistant unavailable."
            }
        }
    }

    fun applyBanglishSuggestion(chosenText: String) {
        val clipped = chosenText.take(1000)
        _composerText.value = clipped
        _banglishAssist.value = null
        syncTypingForDraft(clipped)
    }

    fun setSmartReplyLanguageFilter(language: SmartReplyLanguage?) {
        _smartReplyLanguageFilter.value = language
    }

    fun dismissSmartReplies() {
        smartReplyJob?.cancel()
        _smartReplyState.value = null
        lastSmartReplyContextKey = null
    }

    fun refreshSmartRepliesForActiveChat(
        conversation: Conversation?,
        messages: List<ChatMessage>,
        quietFocusEnabled: Boolean,
    ) {
        if (quietFocusEnabled || conversation == null) {
            dismissSmartReplies()
            return
        }
        val latestIncoming = AiChatHelperRepository.latestIncomingMessageForSmartReply(messages, currentUserId)
        if (latestIncoming == null) {
            dismissSmartReplies()
            return
        }
        val contextKey = "${conversation.id}|${latestIncoming.id}|${messages.size}|${conversation.anchorMessageId.orEmpty()}|${conversation.resolvedMood().key}"
        if (contextKey == lastSmartReplyContextKey && _smartReplyState.value != null) {
            return
        }
        lastSmartReplyContextKey = contextKey
        launchSmartReplyGeneration(
            conversation = conversation,
            messages = messages,
            debounceMs = 250L,
        )
    }

    fun generateSmartReplies(
        conversation: Conversation?,
        messages: List<ChatMessage>,
    ) {
        if (conversation == null) return
        val latest = messages.lastOrNull()
        lastSmartReplyContextKey = "manual|${conversation.id}|${latest?.id.orEmpty()}|${messages.size}|${conversation.anchorMessageId.orEmpty()}|${conversation.resolvedMood().key}"
        launchSmartReplyGeneration(
            conversation = conversation,
            messages = messages,
            debounceMs = 0L,
        )
    }

    private fun launchSmartReplyGeneration(
        conversation: Conversation,
        messages: List<ChatMessage>,
        debounceMs: Long,
    ) {
        smartReplyJob?.cancel()
        smartReplyJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _smartReplyState.value = UiState.Loading
            val result = aiHelper.suggestSmartReplies(
                conversation = conversation,
                recentMessages = messages,
                currentUserId = currentUserId,
            )
            result.onSuccess { suggestions ->
                _smartReplyState.value = UiState.Success(suggestions)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _smartReplyState.value = UiState.Error(
                    err.localizedMessage ?: "Could not generate English & Bangla smart replies."
                )
            }
        }
    }

    fun renameGroup(
        newTitle: String,
        onComplete: () -> Unit = {},
    ) {
        if (_isGroupSaving.value) return
        viewModelScope.launch {
            _isGroupSaving.value = true
            _actionError.value = null
            val result = repository.renameGroupConversation(conversationId, newTitle)
            _isGroupSaving.value = false
            result.onSuccess {
                onComplete()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not rename group.")
            }
        }
    }

    fun updateGroupAvatar(
        context: Context,
        uri: Uri,
    ) {
        if (_isGroupSaving.value) return
        viewModelScope.launch {
            _isGroupSaving.value = true
            _actionError.value = null
            val compressed = ChatImageCodec.compressUriToAvatarBase64(context, uri).getOrElse { err ->
                _isGroupSaving.value = false
                _actionError.value = err.localizedMessage ?: "Failed to prepare group photo."
                return@launch
            }
            val finalData = ChatStorageHelper.uploadAvatarOrFallback(
                ownerId = "group_$conversationId",
                compressedAvatarBase64 = compressed,
            )
            val result = repository.updateGroupAvatar(conversationId, finalData)
            _isGroupSaving.value = false
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not update group photo.")
            }
        }
    }

    fun removeGroupAvatar() {
        if (_isGroupSaving.value) return
        viewModelScope.launch {
            _isGroupSaving.value = true
            _actionError.value = null
            val result = repository.updateGroupAvatar(conversationId, null)
            _isGroupSaving.value = false
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not remove group photo.")
            }
        }
    }

    fun addGroupMembers(
        conversation: Conversation,
        selectedContacts: List<ContactEntry>,
        actorName: String,
        onComplete: () -> Unit = {},
    ) {
        if (_isGroupSaving.value) return
        viewModelScope.launch {
            _isGroupSaving.value = true
            _actionError.value = null
            val result = repository.addGroupMembers(conversation, selectedContacts, actorName)
            _isGroupSaving.value = false
            result.onSuccess {
                onComplete()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not add members.")
            }
        }
    }

    fun leaveGroup(
        conversation: Conversation,
        onLeft: () -> Unit,
    ) {
        if (_isGroupSaving.value) return
        viewModelScope.launch {
            _isGroupSaving.value = true
            _actionError.value = null
            val result = repository.leaveGroupConversation(conversation)
            _isGroupSaving.value = false
            result.onSuccess {
                onLeft()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not leave group.")
            }
        }
    }

    fun removeGroupMember(
        conversation: Conversation,
        targetUid: String,
        actorName: String,
    ) {
        if (_isGroupSaving.value) return
        viewModelScope.launch {
            _isGroupSaving.value = true
            _actionError.value = null
            val result = repository.removeGroupMember(conversation, targetUid, actorName)
            _isGroupSaving.value = false
            result.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not remove member.")
            }
        }
    }

    fun deleteGroup(
        conversation: Conversation,
        onDeleted: () -> Unit,
    ) {
        if (_isGroupSaving.value) return
        viewModelScope.launch {
            _isGroupSaving.value = true
            _actionError.value = null
            val result = repository.deleteGroupConversation(conversation)
            _isGroupSaving.value = false
            result.onSuccess {
                onDeleted()
            }.onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not delete group.")
            }
        }
    }

    fun startVoiceCall(
        context: Context,
        conversation: Conversation,
        callerName: String,
        isVideo: Boolean = false,
    ) {
        if (activeCallState.value != null || _isStartingCall.value) return
        val allowVideo = isVideo && !conversation.isGroup()
        val isGroupMesh = conversation.isGroup() && !allowVideo
        viewModelScope.launch {
            _isStartingCall.value = true
            _actionError.value = null
            try {
                val result = repository.startVoiceCall(conversation, callerName, isVideo = allowVideo)
                result.onSuccess { session ->
                    if (isGroupMesh) {
                        val mesh = initMeshClient(context, session.id, conversation.memberUids)
                        observeMeshSignals(session.id)
                        observeRemoteIceCandidates(session.id)
                        mesh.syncParticipants(session.activeParticipantUids())
                    } else {
                        val client = initWebRtcClient(context, session.id, role = "caller")
                        observeRemoteIceCandidates(session.id)
                        client.startAsCaller(
                            isVideo = allowVideo,
                            onOfferCreated = { offerSdp ->
                                viewModelScope.launch {
                                    repository.setCallOfferSdp(conversationId, session.id, offerSdp)
                                }
                            },
                            onIceCandidate = { ice ->
                                viewModelScope.launch {
                                    repository.addCallIceCandidate(
                                        conversationId = conversationId,
                                        callId = session.id,
                                        role = "offer",
                                        sdpMid = ice.sdpMid ?: "0",
                                        sdpMLineIndex = ice.sdpMLineIndex,
                                        candidate = ice.sdp,
                                        memberUids = conversation.memberUids,
                                    )
                                }
                            },
                        )
                    }
                }.onFailure { err ->
                    _actionError.value = friendlyFirestoreMessage(err, "Could not start call.")
                }
            } finally {
                _isStartingCall.value = false
            }
        }
    }

    fun acceptVoiceCall(
        context: Context,
        call: VoiceCallSession,
    ) {
        val conv = (conversationState.value as? UiState.Success)?.data
        val isGroupMesh = !call.isVideoCall() && (conv?.isGroup() == true || call.memberUids.size > 2)
        viewModelScope.launch {
            if (isGroupMesh) {
                if (!call.canJoinMoreParticipants(currentUserId)) {
                    _actionError.value = "Group call has reached the $MAX_GROUP_MESH_PARTICIPANTS-person limit."
                    return@launch
                }
                val joinResult = repository.joinGroupCall(conversationId, call.id)
                joinResult.onFailure { err ->
                    _actionError.value = friendlyFirestoreMessage(err, "Could not join group call.")
                    return@launch
                }
                val updatedCall = joinResult.getOrNull() ?: call
                if (activeSessionCallId != call.id || meshClient == null) {
                    val mesh = initMeshClient(context, call.id, call.memberUids)
                    observeMeshSignals(call.id)
                    observeRemoteIceCandidates(call.id)
                    mesh.syncParticipants(updatedCall.activeParticipantUids())
                }
                return@launch
            }

            val latestCall = activeCallState.value?.takeIf { it.id == call.id } ?: call
            val alreadyInitialized = activeSessionCallId == call.id && webRtcRole == "callee"
            if (!alreadyInitialized) {
                val client = initWebRtcClient(context, call.id, role = "callee")
                observeRemoteIceCandidates(call.id)
                val existingOffer = latestCall.offerSdp
                if (!existingOffer.isNullOrBlank()) {
                    lastConsumedOfferSdp = existingOffer
                    startCalleeAnswerFlow(client, latestCall, existingOffer)
                }
            } else {
                val client = webRtcClient
                val existingOffer = latestCall.offerSdp
                if (client != null && !existingOffer.isNullOrBlank() && lastConsumedOfferSdp != existingOffer) {
                    lastConsumedOfferSdp = existingOffer
                    startCalleeAnswerFlow(client, latestCall, existingOffer)
                }
            }
            repository.updateCallStatus(
                conversationId = conversationId,
                callId = call.id,
                status = "connected",
                durationSec = 0L,
            ).onFailure { err ->
                _actionError.value = friendlyFirestoreMessage(err, "Could not answer call.")
            }
        }
    }

    private fun startCalleeAnswerFlow(
        client: WebRtcVoiceCallClient,
        call: VoiceCallSession,
        offerSdp: String,
    ) {
        client.startAsCallee(
            offerSdp = offerSdp,
            isVideo = call.isVideoCall(),
            onAnswerCreated = { answerSdp ->
                viewModelScope.launch {
                    repository.setCallAnswerSdp(
                        conversationId = conversationId,
                        callId = call.id,
                        answerSdp = answerSdp,
                    )
                }
            },
            onIceCandidate = { ice ->
                viewModelScope.launch {
                    repository.addCallIceCandidate(
                        conversationId = conversationId,
                        callId = call.id,
                        role = "answer",
                        sdpMid = ice.sdpMid ?: "0",
                        sdpMLineIndex = ice.sdpMLineIndex,
                        candidate = ice.sdp,
                        memberUids = call.memberUids,
                    )
                }
            },
        )
    }

    fun toggleCameraEnabled() {
        val next = !_isCameraEnabled.value
        webRtcClient?.setVideoEnabled(next)
    }

    fun switchCamera() {
        webRtcClient?.switchCamera()
    }

    private fun initWebRtcClient(
        context: Context,
        callId: String,
        role: String,
    ): WebRtcVoiceCallClient {
        cleanupWebRtc(stopForegroundService = false)
        val client = WebRtcVoiceCallClient(context.applicationContext)
        webRtcClient = client
        activeSessionCallId = callId
        webRtcRole = role
        lastAppliedAnswerSdp = null
        lastConsumedOfferSdp = null
        iceRestartAttemptCount = 0

        iceStateJob = viewModelScope.launch {
            client.iceState.collect { state ->
                _callIceState.value = state
                val currentCall = activeCallState.value
                if (role == "caller" &&
                    state == PeerConnection.IceConnectionState.FAILED &&
                    iceRestartAttemptCount < 2 &&
                    currentCall != null &&
                    currentCall.id == callId &&
                    currentCall.isConnected()
                ) {
                    iceRestartAttemptCount += 1
                    client.restartIceAsCaller(isVideo = currentCall.isVideoCall()) { newOffer ->
                        viewModelScope.launch {
                            repository.setCallOfferSdp(conversationId, callId, newOffer)
                        }
                    }
                }
            }
        }
        webRtcErrorJob = viewModelScope.launch {
            client.callError.collect { err ->
                if (!err.isNullOrBlank()) {
                    _actionError.value = err
                }
            }
        }
        eglContextJob = viewModelScope.launch {
            client.eglBaseContextFlow.collect { _activeCallEglContext.value = it }
        }
        localVideoJob = viewModelScope.launch {
            client.localVideoTrack.collect { _localVideoTrack.value = it }
        }
        remoteVideoJob = viewModelScope.launch {
            client.remoteVideoTrack.collect { _remoteVideoTrack.value = it }
        }
        cameraEnabledJob = viewModelScope.launch {
            client.isCameraEnabled.collect { _isCameraEnabled.value = it }
        }
        frontCameraJob = viewModelScope.launch {
            client.isFrontCamera.collect { _isFrontCamera.value = it }
        }
        return client
    }

    private fun initMeshClient(
        context: Context,
        callId: String,
        memberUids: List<String>,
    ): WebRtcMeshCallClient {
        cleanupWebRtc(stopForegroundService = false)
        val client = WebRtcMeshCallClient(
            context = context.applicationContext,
            localUid = currentUserId,
            onSendSignal = { toUid, type, sdp ->
                viewModelScope.launch {
                    repository.sendMeshSignal(
                        conversationId = conversationId,
                        callId = callId,
                        toUid = toUid,
                        type = type,
                        sdp = sdp,
                        memberUids = memberUids,
                    )
                }
            },
            onSendIceCandidate = { targetUid, ice ->
                viewModelScope.launch {
                    repository.addCallIceCandidate(
                        conversationId = conversationId,
                        callId = callId,
                        role = "offer",
                        sdpMid = ice.sdpMid ?: "0",
                        sdpMLineIndex = ice.sdpMLineIndex,
                        candidate = ice.sdp,
                        memberUids = memberUids,
                        targetUid = targetUid,
                    )
                }
            },
        )
        meshClient = client
        activeSessionCallId = callId
        webRtcRole = "mesh"

        iceStateJob = viewModelScope.launch {
            client.combinedIceState.collect { _callIceState.value = it }
        }
        meshPeerUidsJob = viewModelScope.launch {
            client.connectedPeerUids.collect { _connectedMeshPeerUids.value = it }
        }
        webRtcErrorJob = viewModelScope.launch {
            client.callError.collect { err ->
                if (!err.isNullOrBlank()) {
                    _actionError.value = err
                }
            }
        }
        return client
    }

    private fun observeMeshSignals(callId: String) {
        meshSignalsJob?.cancel()
        meshSignalsJob = viewModelScope.launch {
            repository.observeMeshSignals(conversationId, callId, currentUserId)
                .catch { /* ignore transient close */ }
                .collect { signals ->
                    val client = meshClient ?: return@collect
                    signals.forEach { sig ->
                        if (sig.toUid == currentUserId && sig.fromUid != currentUserId) {
                            client.handleRemoteSignal(sig.fromUid, sig.type, sig.sdp)
                        }
                    }
                }
        }
    }

    private fun observeRemoteIceCandidates(callId: String) {
        iceCandidatesJob?.cancel()
        iceCandidatesJob = viewModelScope.launch {
            repository.observeCallIceCandidates(conversationId, callId, currentUserId)
                .catch { /* ignore transient close */ }
                .collect { candidates ->
                    val mesh = meshClient
                    if (mesh != null) {
                        candidates.forEach { cand ->
                            if (cand.senderId != currentUserId &&
                                (cand.targetUid.isNullOrBlank() || cand.targetUid == currentUserId)
                            ) {
                                mesh.addRemoteIceCandidate(
                                    candidateId = cand.id,
                                    fromUid = cand.senderId,
                                    sdpMid = cand.sdpMid,
                                    sdpMLineIndex = cand.sdpMLineIndex,
                                    candidateSdp = cand.candidate,
                                )
                            }
                        }
                    } else {
                        val client = webRtcClient ?: return@collect
                        candidates.forEach { cand ->
                            if (cand.senderId != currentUserId) {
                                client.addRemoteIceCandidate(
                                    candidateId = cand.id,
                                    sdpMid = cand.sdpMid,
                                    sdpMLineIndex = cand.sdpMLineIndex,
                                    candidateSdp = cand.candidate,
                                )
                            }
                        }
                    }
                }
        }
    }

    private fun cleanupWebRtc(stopForegroundService: Boolean = true) {
        iceCandidatesJob?.cancel()
        iceCandidatesJob = null
        meshSignalsJob?.cancel()
        meshSignalsJob = null
        meshPeerUidsJob?.cancel()
        meshPeerUidsJob = null
        iceStateJob?.cancel()
        iceStateJob = null
        webRtcErrorJob?.cancel()
        webRtcErrorJob = null
        eglContextJob?.cancel()
        eglContextJob = null
        localVideoJob?.cancel()
        localVideoJob = null
        remoteVideoJob?.cancel()
        remoteVideoJob = null
        cameraEnabledJob?.cancel()
        cameraEnabledJob = null
        frontCameraJob?.cancel()
        frontCameraJob = null
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        _activeCallEglContext.value = null
        _isCameraEnabled.value = true
        _isFrontCamera.value = true
        _connectedMeshPeerUids.value = emptySet()
        webRtcClient?.dispose()
        webRtcClient = null
        meshClient?.dispose()
        meshClient = null
        activeSessionCallId = null
        webRtcRole = null
        lastAppliedAnswerSdp = null
        lastConsumedOfferSdp = null
        iceRestartAttemptCount = 0
        _callIceState.value = null
        if (stopForegroundService) {
            appContext?.let { FaizoCallForegroundService.stop(it) }
        }
    }

    fun declineVoiceCall(
        call: VoiceCallSession,
        conversation: Conversation? = null,
        senderName: String = "",
    ) {
        val isGroupCall = conversation?.isGroup() == true || call.memberUids.size > 2
        if (isGroupCall && call.activeParticipantUids().size >= 2) {
            // Multiple participants are already talking on the group mesh call; dismissing only locally skips ringing
            cleanupWebRtc()
            return
        }
        cleanupWebRtc()
        CoroutineScope(NonCancellable + Dispatchers.IO).launch {
            val result = repository.updateCallStatus(
                conversationId = conversationId,
                callId = call.id,
                status = "declined",
                durationSec = 0L,
            )
            if (result.isSuccess && conversation != null) {
                val safeName = senderName.trim().ifBlank { "Member" }
                val logText = if (call.isVideoCall()) "Declined video call" else "Declined voice call"
                repository.sendMessage(
                    conversation = conversation,
                    senderName = safeName,
                    rawText = logText,
                    messageType = MessageType.CALL_LOG,
                )
            }
        }
    }

    fun handleCallRingTimeout(
        call: VoiceCallSession,
        conversation: Conversation?,
        senderName: String,
    ) {
        if (!call.isRinging() || call.callerId != currentUserId) return
        cleanupWebRtc()
        CoroutineScope(NonCancellable + Dispatchers.IO).launch {
            val result = repository.updateCallStatus(
                conversationId = conversationId,
                callId = call.id,
                status = "missed",
                durationSec = 0L,
            )
            if (result.isSuccess && conversation != null) {
                val logText = if (call.isVideoCall()) "Missed video call" else "Missed voice call"
                repository.sendMessage(
                    conversation = conversation,
                    senderName = senderName,
                    rawText = logText,
                    messageType = MessageType.CALL_LOG,
                )
            }
        }
    }

    fun endVoiceCall(
        call: VoiceCallSession,
        conversation: Conversation?,
        senderName: String,
        elapsedSeconds: Long,
    ) {
        val isGroupCall = conversation?.isGroup() == true || call.memberUids.size > 2
        val isUnansweredCallerEnd = call.isRinging() && call.callerId == currentUserId
        cleanupWebRtc()
        CoroutineScope(NonCancellable + Dispatchers.IO).launch {
            if (isGroupCall) {
                val leaveResult = repository.leaveGroupCall(
                    conversationId = conversationId,
                    callId = call.id,
                    elapsedSeconds = elapsedSeconds,
                )
                val didEndCompletely = leaveResult.getOrNull() == true
                if (didEndCompletely && conversation != null) {
                    if (elapsedSeconds > 0L) {
                        val formatted = String.format("%d:%02d", elapsedSeconds / 60L, elapsedSeconds % 60L)
                        repository.sendMessage(
                            conversation = conversation,
                            senderName = senderName,
                            rawText = "Group voice call ($formatted)",
                            messageType = MessageType.CALL_LOG,
                            mediaDurationSec = elapsedSeconds.coerceIn(1L, 86400L),
                        )
                    } else if (isUnansweredCallerEnd) {
                        repository.sendMessage(
                            conversation = conversation,
                            senderName = senderName,
                            rawText = "Missed voice call",
                            messageType = MessageType.CALL_LOG,
                        )
                    }
                }
                return@launch
            }

            val nextStatus = if (isUnansweredCallerEnd) "missed" else "ended"
            val result = repository.updateCallStatus(
                conversationId = conversationId,
                callId = call.id,
                status = nextStatus,
                durationSec = elapsedSeconds,
            )
            if (result.isSuccess && conversation != null) {
                if (elapsedSeconds > 0L) {
                    val formatted = String.format("%d:%02d", elapsedSeconds / 60L, elapsedSeconds % 60L)
                    val prefix = if (call.isVideoCall()) "Video call" else "Voice call"
                    repository.sendMessage(
                        conversation = conversation,
                        senderName = senderName,
                        rawText = "$prefix ($formatted)",
                        messageType = MessageType.CALL_LOG,
                        mediaDurationSec = elapsedSeconds.coerceIn(1L, 86400L),
                    )
                } else if (isUnansweredCallerEnd) {
                    val logText = if (call.isVideoCall()) "Missed video call" else "Missed voice call"
                    repository.sendMessage(
                        conversation = conversation,
                        senderName = senderName,
                        rawText = logText,
                        messageType = MessageType.CALL_LOG,
                    )
                }
            }
        }
    }

    fun toggleCallMute(call: VoiceCallSession) {
        val nextMuted = currentUserId !in call.mutedUids
        webRtcClient?.setMuted(nextMuted)
        meshClient?.setMuted(nextMuted)
        viewModelScope.launch {
            repository.toggleCallMute(conversationId, call)
        }
    }

    companion object {
        internal fun filterVisibleAfterClear(
            messages: List<ChatMessage>,
            clearedAtMillis: Long?,
        ): List<ChatMessage> {
            if (clearedAtMillis == null || clearedAtMillis <= 0L) return messages
            return messages.filter { msg ->
                val createdMillis = msg.createdAt?.toDate()?.time ?: Long.MAX_VALUE
                createdMillis > clearedAtMillis
            }
        }

        internal fun sliceMessagesPage(
            messages: List<ChatMessage>,
            limit: Int,
        ): List<ChatMessage> {
            val safeLimit = limit.coerceAtLeast(1)
            return if (messages.size <= safeLimit) messages else messages.takeLast(safeLimit)
        }

        internal fun filterDisplayablePendingUploads(
            pendingUploads: List<PendingMediaUpload>,
            visibleMessages: List<ChatMessage>,
        ): List<PendingMediaUpload> {
            if (pendingUploads.isEmpty()) return emptyList()
            val visibleIds = visibleMessages.mapTo(HashSet(visibleMessages.size)) { it.id }
            return pendingUploads.filter { up -> up.localId !in visibleIds }
        }

        internal fun recoverLoadedPendingUploads(
            saved: List<PendingMediaUpload>,
            visibleMessageIds: Set<String>,
            inFlightIds: Set<String>,
            existingIds: Set<String>,
        ): List<PendingMediaUpload> {
            return saved
                .filterNot { it.localId in visibleMessageIds || it.localId in existingIds }
                .map { item ->
                    if (!item.isFailed && item.localId !in inFlightIds) {
                        item.copy(
                            isFailed = true,
                            errorMessage = "Paused — tap Retry to send.",
                        )
                    } else {
                        item
                    }
                }
        }
    }
}
