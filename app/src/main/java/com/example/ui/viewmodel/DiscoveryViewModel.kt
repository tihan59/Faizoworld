package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.PhoneAndLookupUtils
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.ContactEntry
import com.example.data.model.UiState
import com.example.data.model.UserLookup
import com.example.data.model.UserProfile
import com.example.data.qr.QrFriendPayload
import com.example.data.repository.FaizoRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface FriendLookupState {
    data object Idle : FriendLookupState
    data object Searching : FriendLookupState
    data class Found(val user: UserLookup) : FriendLookupState
    data object NotFound : FriendLookupState
    data class Error(val message: String) : FriendLookupState
}

class DiscoveryViewModel(
    private val repository: FaizoRepository,
    private val currentUserId: String,
) : ViewModel() {

    val contactsState: StateFlow<UiState<List<ContactEntry>>> =
        repository.observeContacts(currentUserId)
            .map<List<ContactEntry>, UiState<List<ContactEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(friendlyFirestoreMessage(root, "Failed to load contacts")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _lookupState = MutableStateFlow<FriendLookupState>(FriendLookupState.Idle)
    val lookupState: StateFlow<FriendLookupState> = _lookupState.asStateFlow()

    private val _isCreatingChat = MutableStateFlow(false)
    val isCreatingChat: StateFlow<Boolean> = _isCreatingChat.asStateFlow()

    private val _creationError = MutableStateFlow<String?>(null)
    val creationError: StateFlow<String?> = _creationError.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (_lookupState.value !is FriendLookupState.Idle) {
            _lookupState.value = FriendLookupState.Idle
        }
    }

    fun searchFriend() {
        val raw = _searchQuery.value.trim()
        if (raw.isBlank()) {
            _lookupState.value = FriendLookupState.Error("Enter a +880 phone number or email address.")
            return
        }
        viewModelScope.launch {
            _lookupState.value = FriendLookupState.Searching
            val result = repository.findUserByQuery(raw)
            result.onSuccess { lookup ->
                when {
                    lookup == null -> _lookupState.value = FriendLookupState.NotFound
                    lookup.uid == currentUserId -> _lookupState.value =
                        FriendLookupState.Error("That is your own FaizoWorld account.")
                    else -> {
                        repository.saveContact(lookup)
                        _lookupState.value = FriendLookupState.Found(lookup)
                    }
                }
            }.onFailure { err ->
                _lookupState.value = FriendLookupState.Error(
                    err.localizedMessage ?: "Lookup failed. Please check the number or email."
                )
            }
        }
    }

    fun lookupFromQrPayload(payload: QrFriendPayload) {
        if (payload.uid == currentUserId) {
            _lookupState.value = FriendLookupState.Error("That is your own FaizoWorld account.")
            return
        }
        viewModelScope.launch {
            _lookupState.value = FriendLookupState.Searching
            val result = repository.findUserByLookupId(payload.lookupId)
            val resolved = result.getOrNull() ?: UserLookup(
                uid = payload.uid,
                name = payload.name,
                phoneHint = payload.phoneHint,
                avatarColorIndex = PhoneAndLookupUtils.avatarIndexForUid(payload.uid),
            )
            repository.saveContact(resolved)
            _lookupState.value = FriendLookupState.Found(resolved)
        }
    }

    fun startDirectChat(
        currentUser: UserProfile,
        target: UserLookup,
        onConversationReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isCreatingChat.value = true
            _creationError.value = null
            val result = repository.getOrCreateDirectConversation(currentUser, target)
            _isCreatingChat.value = false
            result.onSuccess { convId ->
                onConversationReady(convId)
            }.onFailure { err ->
                _creationError.value = friendlyFirestoreMessage(err, "Could not start chat.")
            }
        }
    }

    fun startDirectChatFromContact(
        currentUser: UserProfile,
        contact: ContactEntry,
        onConversationReady: (String) -> Unit,
    ) {
        startDirectChat(
            currentUser = currentUser,
            target = UserLookup(
                uid = contact.contactUid,
                name = contact.name,
                phoneHint = contact.phoneHint,
                avatarColorIndex = contact.avatarColorIndex,
                avatarData = contact.avatarData,
            ),
            onConversationReady = onConversationReady,
        )
    }

    fun createGroupChat(
        currentUser: UserProfile,
        groupTitle: String,
        selectedContacts: List<ContactEntry>,
        onConversationReady: (String) -> Unit,
    ) {
        viewModelScope.launch {
            _isCreatingChat.value = true
            _creationError.value = null
            val result = repository.createGroupConversation(currentUser, groupTitle, selectedContacts)
            _isCreatingChat.value = false
            result.onSuccess { convId ->
                onConversationReady(convId)
            }.onFailure { err ->
                _creationError.value = friendlyFirestoreMessage(err, "Could not create group chat.")
            }
        }
    }

    fun removeSavedContact(contactUid: String) {
        viewModelScope.launch {
            _creationError.value = null
            val result = repository.deleteContact(contactUid)
            result.onFailure { err ->
                _creationError.value = friendlyFirestoreMessage(err, "Could not remove contact.")
            }
        }
    }

    fun resetCreationError() {
        _creationError.value = null
    }

    companion object {
        internal fun filterSavedContacts(
            contacts: List<ContactEntry>,
            query: String,
        ): List<ContactEntry> {
            val trimmed = query.trim()
            if (trimmed.isBlank()) return contacts
            val digitsQuery = trimmed.filter { it.isDigit() }
            return contacts.filter { entry ->
                entry.name.contains(trimmed, ignoreCase = true) ||
                    entry.phoneHint.contains(trimmed, ignoreCase = true) ||
                    (digitsQuery.length >= 3 && entry.phoneHint.filter { it.isDigit() }.contains(digitsQuery.takeLast(4)))
            }
        }
    }
}
