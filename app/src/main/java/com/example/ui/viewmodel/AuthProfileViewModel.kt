package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.PhoneAndLookupUtils
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.firebase.reauthenticateWithGoogle
import com.example.data.media.ChatImageCodec
import com.example.data.media.ChatStorageHelper
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.FaizoRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

data class ProfileOnboardingState(
    val displayName: String = "",
    val emailInput: String = "",
    val phoneInput: String = "+880",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
)

class AuthProfileViewModel(
    private val repository: FaizoRepository,
    private val currentUserId: String,
    initialDisplayName: String,
    initialPhoneNumber: String = "",
    private val userEmail: String,
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            emit(UiState.Error(friendlyFirestoreMessage(root, "Failed to load profile")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    private val _onboardingState = MutableStateFlow(
        createInitialOnboardingState(
            initialDisplayName = initialDisplayName,
            initialPhoneNumber = initialPhoneNumber,
            userEmail = userEmail,
        )
    )
    val onboardingState: StateFlow<ProfileOnboardingState> = _onboardingState.asStateFlow()

    private val _profileEditMessage = MutableStateFlow<String?>(null)
    val profileEditMessage: StateFlow<String?> = _profileEditMessage.asStateFlow()

    private val _isSavingProfile = MutableStateFlow(false)
    val isSavingProfile: StateFlow<Boolean> = _isSavingProfile.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _requiresRecentLoginForDelete = MutableStateFlow(false)
    val requiresRecentLoginForDelete: StateFlow<Boolean> = _requiresRecentLoginForDelete.asStateFlow()

    fun updateOnboardingName(name: String) {
        _onboardingState.value = _onboardingState.value.copy(
            displayName = name,
            errorMessage = null,
        )
    }

    fun updateOnboardingPhone(phone: String) {
        _onboardingState.value = _onboardingState.value.copy(
            phoneInput = phone,
            errorMessage = null,
        )
    }

    fun completeProfile() {
        val state = _onboardingState.value
        if (state.isSubmitting) return

        val name = state.displayName.trim()
        if (name.isBlank() || name.length > 50) {
            _onboardingState.value = state.copy(
                errorMessage = "Enter a display name (1–50 characters).",
            )
            return
        }

        val normalizedPhone = PhoneAndLookupUtils.normalizeBdPhone(state.phoneInput)
        if (normalizedPhone == null) {
            _onboardingState.value = state.copy(
                errorMessage = "Enter a valid Bangladeshi mobile number (e.g. +8801712345678 or 01712345678).",
            )
            return
        }

        val resolvedEmail = state.emailInput.trim().ifBlank { userEmail.trim() }

        viewModelScope.launch {
            _onboardingState.value = _onboardingState.value.copy(
                isSubmitting = true,
                errorMessage = null,
            )
            val result = repository.saveOrUpdateUserProfile(
                name = name,
                email = resolvedEmail,
                rawPhone = normalizedPhone,
            )
            result.onSuccess {
                _onboardingState.value = _onboardingState.value.copy(isSubmitting = false)
            }.onFailure { err ->
                _onboardingState.value = _onboardingState.value.copy(
                    isSubmitting = false,
                    errorMessage = friendlyFirestoreMessage(err, "Failed to save your profile."),
                )
            }
        }
    }

    fun updateExistingProfile(
        newName: String,
        newRawPhone: String,
        oldPhoneNumber: String,
        currentEmail: String = userEmail,
        onComplete: () -> Unit,
    ) {
        if (_isSavingProfile.value) return
        viewModelScope.launch {
            _isSavingProfile.value = true
            _profileEditMessage.value = null
            val result = repository.saveOrUpdateUserProfile(
                name = newName,
                email = currentEmail,
                rawPhone = newRawPhone,
                oldPhoneNumber = oldPhoneNumber,
            )
            _isSavingProfile.value = false
            result.onSuccess {
                _profileEditMessage.value = "Profile updated successfully."
                onComplete()
            }.onFailure { err ->
                _profileEditMessage.value = friendlyFirestoreMessage(err, "Could not update profile.")
            }
        }
    }

    fun updateProfileAvatar(
        context: Context,
        uri: Uri,
        currentUser: UserProfile,
    ) {
        if (_isSavingProfile.value) return
        viewModelScope.launch {
            _isSavingProfile.value = true
            _profileEditMessage.value = null
            val compressed = ChatImageCodec.compressUriToAvatarBase64(context, uri).getOrElse { err ->
                _isSavingProfile.value = false
                _profileEditMessage.value = err.localizedMessage ?: "Could not prepare photo."
                return@launch
            }
            val finalAvatarData = ChatStorageHelper.uploadAvatarOrFallback(
                ownerId = currentUser.uid,
                compressedAvatarBase64 = compressed,
            )
            val result = repository.updateProfileAvatar(currentUser, finalAvatarData)
            _isSavingProfile.value = false
            result.onSuccess {
                _profileEditMessage.value = "Profile photo updated."
            }.onFailure { err ->
                _profileEditMessage.value = friendlyFirestoreMessage(err, "Could not update profile photo.")
            }
        }
    }

    fun removeProfileAvatar(currentUser: UserProfile) {
        if (_isSavingProfile.value) return
        viewModelScope.launch {
            _isSavingProfile.value = true
            _profileEditMessage.value = null
            val result = repository.updateProfileAvatar(currentUser, null)
            _isSavingProfile.value = false
            result.onSuccess {
                _profileEditMessage.value = "Profile photo removed."
            }.onFailure { err ->
                _profileEditMessage.value = friendlyFirestoreMessage(err, "Could not remove profile photo.")
            }
        }
    }

    fun setUserBlocked(
        targetUid: String,
        blocked: Boolean,
        currentBlockedUids: List<String>,
    ) {
        viewModelScope.launch {
            val result = repository.setUserBlocked(targetUid, blocked, currentBlockedUids)
            result.onFailure { err ->
                _profileEditMessage.value = friendlyFirestoreMessage(err, "Could not update block list.")
            }
        }
    }

    fun updateBioAndOnlinePrivacy(
        currentUser: UserProfile,
        bio: String?,
        showOnlineStatus: Boolean,
        successMessage: String? = null,
        onComplete: () -> Unit = {},
    ) {
        if (_isSavingProfile.value) return
        viewModelScope.launch {
            _isSavingProfile.value = true
            _profileEditMessage.value = null
            val result = repository.updateBioAndOnlinePrivacy(
                currentUser = currentUser,
                rawBio = bio,
                showOnlineStatus = showOnlineStatus,
            )
            _isSavingProfile.value = false
            result.onSuccess {
                if (!successMessage.isNullOrBlank()) {
                    _profileEditMessage.value = successMessage
                }
                onComplete()
            }.onFailure { err ->
                _profileEditMessage.value = friendlyFirestoreMessage(err, "Could not update profile settings.")
            }
        }
    }

    fun clearProfileMessage() {
        _profileEditMessage.value = null
    }

    fun dismissRecentLoginPrompt() {
        _requiresRecentLoginForDelete.value = false
    }

    fun performSafeLogout(
        credentialManager: CredentialManager,
        showOnlineStatus: Boolean,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                runCatching { repository.deleteDeviceToken() }
                runCatching {
                    repository.updatePresence(
                        online = false,
                        showOnlineStatus = showOnlineStatus,
                    )
                }
                runCatching {
                    withTimeout(2_500L) {
                        FirebaseMessaging.getInstance().deleteToken().await()
                    }
                }
                runCatching {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
                Firebase.auth.signOut()
                onComplete()
            }
        }
    }

    fun deleteAccount(
        context: Context,
        credentialManager: CredentialManager,
        currentUser: UserProfile,
        reauthenticateFirst: Boolean = false,
    ) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            _isDeletingAccount.value = true
            _profileEditMessage.value = null
            try {
                val firebaseUser = Firebase.auth.currentUser
                if (firebaseUser == null) {
                    _isDeletingAccount.value = false
                    _profileEditMessage.value = "Session expired. Please sign in again."
                    return@launch
                }

                if (reauthenticateFirst) {
                    val reauth = reauthenticateWithGoogle(context, credentialManager)
                    if (reauth.isFailure) {
                        _isDeletingAccount.value = false
                        _profileEditMessage.value = reauth.exceptionOrNull()?.localizedMessage
                            ?: "Google verification failed."
                        return@launch
                    }
                    _requiresRecentLoginForDelete.value = false
                } else {
                    val lastSignInMs = firebaseUser.metadata?.lastSignInTimestamp ?: 0L
                    if (lastSignInMs > 0L && (System.currentTimeMillis() - lastSignInMs) > 240_000L) {
                        _isDeletingAccount.value = false
                        _requiresRecentLoginForDelete.value = true
                        return@launch
                    }
                }

                // Purge owned Firestore documents & Storage avatar while user session is valid
                val purgeResult = repository.deleteCurrentUserAccountData(currentUser)
                if (purgeResult.isFailure) {
                    _isDeletingAccount.value = false
                    _profileEditMessage.value = friendlyFirestoreMessage(
                        purgeResult.exceptionOrNull() ?: IllegalStateException("Cleanup error"),
                        "Could not remove user data.",
                    )
                    return@launch
                }

                withContext(NonCancellable) {
                    runCatching {
                        withTimeout(2_500L) {
                            FirebaseMessaging.getInstance().deleteToken().await()
                        }
                    }
                    runCatching {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    }
                    firebaseUser.delete().await()
                    Firebase.auth.signOut()
                }
                _isDeletingAccount.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (_: FirebaseAuthRecentLoginRequiredException) {
                _isDeletingAccount.value = false
                _requiresRecentLoginForDelete.value = true
            } catch (e: Exception) {
                _isDeletingAccount.value = false
                _profileEditMessage.value = friendlyFirestoreMessage(e, "Could not delete account.")
            }
        }
    }

    companion object {
        internal fun createInitialOnboardingState(
            initialDisplayName: String,
            initialPhoneNumber: String,
            userEmail: String,
        ): ProfileOnboardingState {
            val verifiedBdPhone = PhoneAndLookupUtils.normalizeBdPhone(initialPhoneNumber)
            return ProfileOnboardingState(
                displayName = initialDisplayName,
                emailInput = userEmail.trim(),
                phoneInput = verifiedBdPhone ?: initialPhoneNumber.ifBlank { "+880" },
            )
        }
    }
}
