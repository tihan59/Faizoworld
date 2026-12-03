package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.CallHistoryItem
import com.example.data.model.ChatFilter
import com.example.data.model.Conversation
import com.example.data.model.ConversationSearchMatch
import com.example.data.model.MessageSearchHit
import com.example.data.model.UiState
import com.example.data.model.UserPresence
import com.example.data.repository.FaizoRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ChatsViewModel(
    private val repository: FaizoRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activeFilter = MutableStateFlow(ChatFilter.ALL)
    val activeFilter: StateFlow<ChatFilter> = _activeFilter.asStateFlow()

    private val _lockedConversationIds = MutableStateFlow<Set<String>>(emptySet())
    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _remoteSearchState = MutableStateFlow<UiState<List<ConversationSearchMatch>>?>(null)
    private var searchJob: Job? = null

    private val _callHistoryState = MutableStateFlow<UiState<List<CallHistoryItem>>>(UiState.Success(emptyList()))
    val callHistoryState: StateFlow<UiState<List<CallHistoryItem>>> = _callHistoryState.asStateFlow()
    private var callHistoryJob: Job? = null

    val filteredCallHistoryState: StateFlow<UiState<List<CallHistoryItem>>> =
        combine(_callHistoryState, _searchQuery) { state, query ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> UiState.Success(filterCallHistory(state.data, query))
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList()),
        )

    private val _retryTrigger = MutableStateFlow(0)

    private val rawConversations: StateFlow<UiState<List<Conversation>>> =
        _retryTrigger
            .flatMapLatest {
                repository.observeConversations(currentUserId)
                    .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val root = firestoreError ?: error
                        emit(UiState.Error(friendlyFirestoreMessage(root, "Failed to load conversations")))
                    }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val rawConversationsList: StateFlow<List<Conversation>> = rawConversations
        .map { state -> if (state is UiState.Success) state.data else emptyList() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val hasLoadedConversations: StateFlow<Boolean> = rawConversations
        .map { state -> state !is UiState.Loading }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = false,
        )

    val incomingCallConversation: StateFlow<Conversation?> = rawConversationsList
        .map { conversations ->
            conversations.firstOrNull { it.hasIncomingCallFor(currentUserId) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = null,
        )

    val filteredConversationsState: StateFlow<UiState<List<Conversation>>> =
        combine(
            rawConversations,
            _searchQuery,
            _activeFilter,
            _remoteSearchState,
            _lockedConversationIds,
        ) { rawState, query, filter, remoteState, lockedIds ->
            val trimmed = query.trim()
            if (trimmed.isBlank()) {
                when (rawState) {
                    is UiState.Loading -> UiState.Loading
                    is UiState.Error -> rawState
                    is UiState.Success -> UiState.Success(applyTypeFilter(rawState.data, filter, currentUserId, lockedIds))
                }
            } else {
                when (remoteState) {
                    is UiState.Success -> {
                        val matchedConversations = remoteState.data.map { it.conversation }
                        UiState.Success(applyTypeFilter(matchedConversations, filter, currentUserId, lockedIds))
                    }
                    is UiState.Error -> remoteState
                    is UiState.Loading, null -> {
                        when (rawState) {
                            is UiState.Loading -> UiState.Loading
                            is UiState.Error -> rawState
                            is UiState.Success -> {
                                val quickMatches = rawState.data.filter { conv ->
                                    FaizoRepository.matchConversationMetadata(conv, currentUserId, trimmed) != null
                                }
                                UiState.Success(applyTypeFilter(quickMatches, filter, currentUserId, lockedIds))
                            }
                        }
                    }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val searchMatchSnippets: StateFlow<Map<String, String>> =
        combine(_searchQuery, _remoteSearchState) { query, remoteState ->
            if (query.trim().isBlank()) {
                emptyMap()
            } else if (remoteState is UiState.Success) {
                buildMap {
                    remoteState.data.forEach { match ->
                        val hint = when {
                            !match.matchedMessageSnippet.isNullOrBlank() -> match.matchedMessageSnippet
                            !match.matchedParticipantName.isNullOrBlank() -> match.matchedParticipantName
                            else -> null
                        }
                        if (hint != null) {
                            put(match.conversation.id, hint)
                        }
                    }
                }
            } else {
                emptyMap()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap(),
        )

    val searchParticipantBadges: StateFlow<Map<String, String>> =
        combine(_searchQuery, _remoteSearchState) { query, remoteState ->
            if (query.trim().isBlank()) {
                emptyMap()
            } else if (remoteState is UiState.Success) {
                buildMap {
                    remoteState.data.forEach { match ->
                        val participant = match.matchedParticipantName
                        if (!participant.isNullOrBlank()) {
                            put(match.conversation.id, participant)
                        }
                    }
                }
            } else {
                emptyMap()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap(),
        )

    val messageSearchHits: StateFlow<List<MessageSearchHit>> =
        combine(_searchQuery, _activeFilter, _remoteSearchState, _lockedConversationIds) { query, filter, remoteState, lockedIds ->
            if (query.trim().isBlank() || remoteState !is UiState.Success) {
                emptyList()
            } else {
                remoteState.data
                    .filter { match -> applyTypeFilter(listOf(match.conversation), filter, currentUserId, lockedIds).isNotEmpty() }
                    .flatMap { match ->
                        val conv = match.conversation
                        val title = conv.displayTitle(currentUserId)
                        val colorIdx = conv.displayColorIndex(currentUserId)
                        match.matchedMessages.map { msg ->
                            MessageSearchHit(
                                conversationId = conv.id,
                                conversationTitle = title,
                                isGroup = conv.isGroup(),
                                avatarColorIndex = colorIdx,
                                message = msg,
                            )
                        }
                    }
                    .sortedByDescending { (it.message.createdAt ?: Timestamp(0, 0)).toDate().time }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val totalUnreadCount: StateFlow<Int> = rawConversations
        .map { state ->
            if (state is UiState.Success) {
                state.data
                    .filterNot { it.isArchivedBy(currentUserId) }
                    .sumOf { it.unreadFor(currentUserId) }
            } else {
                0
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0,
        )

    val hasAnyConversations: StateFlow<Boolean> = rawConversations
        .map { state -> state is UiState.Success && state.data.isNotEmpty() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = false,
        )

    val presenceMapState: StateFlow<Map<String, UserPresence?>> =
        filteredConversationsState
            .map { state ->
                if (state is UiState.Success) {
                    state.data
                        .flatMap { conv -> conv.memberUids }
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

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        runFirestoreSearch(query, debounceMs = 280L)
    }

    fun submitSearch() {
        runFirestoreSearch(_searchQuery.value, debounceMs = 0L)
    }

    fun updateLockedConversationIds(ids: Set<String>) {
        if (_lockedConversationIds.value != ids) {
            _lockedConversationIds.value = ids
        }
    }

    fun selectFilter(filter: ChatFilter) {
        _activeFilter.value = filter
        if (filter == ChatFilter.CALLS) {
            refreshCallHistory()
        }
    }

    fun refreshCallHistory() {
        val convs = rawConversationsList.value
        callHistoryJob?.cancel()
        if (convs.isEmpty()) {
            _callHistoryState.value = UiState.Success(emptyList())
            return
        }
        _callHistoryState.value = UiState.Loading
        callHistoryJob = viewModelScope.launch {
            val result = repository.fetchCallHistory(currentUserId, convs)
            result.onSuccess { items ->
                _callHistoryState.value = UiState.Success(items)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _callHistoryState.value = UiState.Error(
                    friendlyFirestoreMessage(err, "Could not load call history")
                )
            }
        }
    }

    fun toggleArchiveConversation(conversationId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.toggleArchiveConversation(conversationId, archived)
        }
    }

    fun toggleMuteConversation(conversationId: String, muted: Boolean) {
        viewModelScope.launch {
            repository.toggleMuteConversation(conversationId, muted)
        }
    }

    fun retry() {
        _retryTrigger.value += 1
        if (_searchQuery.value.isNotBlank()) {
            runFirestoreSearch(_searchQuery.value, debounceMs = 0L)
        }
        if (_activeFilter.value == ChatFilter.CALLS) {
            refreshCallHistory()
        }
    }

    fun declineIncomingCall(conversation: Conversation, declinerName: String = "") {
        val callId = conversation.activeCallId ?: return
        val isVideo = conversation.hasIncomingVideoCall()
        viewModelScope.launch {
            val result = repository.updateCallStatus(
                conversationId = conversation.id,
                callId = callId,
                status = "declined",
                durationSec = 0L,
            )
            if (result.isSuccess) {
                val safeName = declinerName.trim().ifBlank {
                    conversation.memberNames[currentUserId]?.trim().orEmpty().ifBlank { "Member" }
                }
                val logText = if (isVideo) "Declined video call" else "Declined voice call"
                repository.sendMessage(
                    conversation = conversation,
                    senderName = safeName,
                    rawText = logText,
                    messageType = com.example.data.model.MessageType.CALL_LOG,
                )
            }
        }
    }

    private fun runFirestoreSearch(query: String, debounceMs: Long) {
        val trimmed = query.trim()
        searchJob?.cancel()
        if (trimmed.isBlank()) {
            _isSearching.value = false
            _remoteSearchState.value = null
            return
        }

        _isSearching.value = true
        searchJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val result = repository.searchConversations(currentUserId, trimmed)
            _isSearching.value = false
            result.onSuccess { matches ->
                _remoteSearchState.value = UiState.Success(matches)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _remoteSearchState.value = UiState.Error(
                    friendlyFirestoreMessage(err, "Could not search conversations")
                )
            }
        }
    }

    companion object {
        internal fun applyTypeFilter(
            conversations: List<Conversation>,
            filter: ChatFilter,
            currentUserId: String,
            lockedConversationIds: Set<String> = emptySet(),
        ): List<Conversation> = conversations.filter { conv ->
            val isLocked = conv.id in lockedConversationIds
            val isArchived = conv.isArchivedBy(currentUserId)
            when (filter) {
                ChatFilter.ALL -> !isLocked && !isArchived
                ChatFilter.DIRECT -> !isLocked && !isArchived && !conv.isGroup()
                ChatFilter.GROUP -> !isLocked && !isArchived && conv.isGroup()
                ChatFilter.UNREAD -> !isLocked && !isArchived && conv.unreadFor(currentUserId) > 0
                ChatFilter.CALLS -> !isLocked && !isArchived
                ChatFilter.ARCHIVED -> !isLocked && isArchived
                ChatFilter.LOCKED -> isLocked
            }
        }

        internal fun filterCallHistory(
            items: List<CallHistoryItem>,
            query: String,
        ): List<CallHistoryItem> {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return items
            val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) return items
            return items.filter { item ->
                val searchable = buildString {
                    append(item.conversationTitle)
                    append(' ')
                    append(item.callerName)
                    append(' ')
                    append(item.callType)
                    append(' ')
                    append(if (item.isVideoCall()) "video ভিডিও" else "voice audio ভয়েস অডিও")
                    append(' ')
                    append(item.status)
                    append(' ')
                    when (item.status.trim().lowercase()) {
                        "missed" -> append("missed মিসড")
                        "declined" -> append("declined প্রত্যাখ্যাত বাতিল")
                        "ended", "connected" -> append("completed answered কল")
                    }
                    if (item.isGroup) append(" group গ্রুপ")
                }
                searchable.contains(trimmed, ignoreCase = true) ||
                    tokens.all { token -> searchable.contains(token, ignoreCase = true) }
            }
        }
    }
}
