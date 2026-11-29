package com.example.ui.viewmodel

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.onGoogleSignInClicked
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LoginUiState(
    val isGoogleSigningIn: Boolean = false,
    val isCheckingAutoSignIn: Boolean = true,
    val errorMessage: String? = null,
)

class LoginViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun resetSessionUi() {
        _uiState.value = LoginUiState(isCheckingAutoSignIn = false)
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(errorMessage = null)
    }

    fun checkAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
    ) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                _uiState.value = _uiState.value.copy(isCheckingAutoSignIn = false)
                onAuthSuccess()
            },
            onUnauthenticated = {
                _uiState.value = _uiState.value.copy(isCheckingAutoSignIn = false)
            },
            scope = viewModelScope,
        )
    }

    fun startGoogleSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
    ) {
        val state = _uiState.value
        if (state.isGoogleSigningIn) return

        _uiState.value = state.copy(
            isGoogleSigningIn = true,
            errorMessage = null,
        )
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                _uiState.value = _uiState.value.copy(isGoogleSigningIn = false)
                onAuthSuccess()
            },
            onAuthError = { msg ->
                _uiState.value = _uiState.value.copy(
                    isGoogleSigningIn = false,
                    errorMessage = msg,
                )
            },
            scope = viewModelScope,
            onAuthCancelled = {
                _uiState.value = _uiState.value.copy(isGoogleSigningIn = false)
            },
        )
    }
}
