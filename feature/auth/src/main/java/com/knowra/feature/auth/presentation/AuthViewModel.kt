package com.knowra.feature.auth.presentation

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.onFailure
import com.knowra.core.common.onSuccess
import com.knowra.core.firebase.auth.AuthState
import com.knowra.feature.auth.domain.usecase.DeleteAccountUseCase
import com.knowra.feature.auth.domain.usecase.ObserveAuthStateUseCase
import com.knowra.feature.auth.domain.usecase.SendPasswordResetUseCase
import com.knowra.feature.auth.domain.usecase.SignInAnonymouslyUseCase
import com.knowra.feature.auth.domain.usecase.SignInWithEmailUseCase
import com.knowra.feature.auth.domain.usecase.SignInWithGoogleUseCase
import com.knowra.feature.auth.domain.usecase.SignOutUseCase
import com.knowra.feature.auth.domain.usecase.SignUpWithEmailUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val signInWithEmailUseCase: SignInWithEmailUseCase,
    private val signUpWithEmailUseCase: SignUpWithEmailUseCase,
    private val signInAnonymouslyUseCase: SignInAnonymouslyUseCase,
    private val signInWithGoogleUseCase: SignInWithGoogleUseCase,
    private val sendPasswordResetUseCase: SendPasswordResetUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase
) : ViewModel() {

    val authState: StateFlow<AuthState> = observeAuthStateUseCase()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun onEmailChanged(email: String) {
        _uiState.update { it.copy(email = email, emailError = null, generalError = null) }
    }

    fun onDisplayNameChanged(name: String) {
        _uiState.update { it.copy(displayName = name, generalError = null) }
    }

    fun onPasswordChanged(password: String) {
        _uiState.update { it.copy(password = password, passwordError = null, generalError = null) }
    }

    fun onConfirmPasswordChanged(password: String) {
        _uiState.update { it.copy(confirmPassword = password, generalError = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun signInWithEmail(onSuccess: () -> Unit = {}) {
        val email = _uiState.value.email
        val password = _uiState.value.password

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null, emailError = null, passwordError = null) }
            val result = signInWithEmailUseCase(email, password)
            result.onSuccess {
                // Signed in: forget what was typed, so the password isn't there after signing out.
                _uiState.value = AuthUiState()
                onSuccess()
            }.onFailure { error, _ ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        emailError = if (error.message.contains("email", ignoreCase = true)) error.message else null,
                        passwordError = if (error.message.contains("password", ignoreCase = true)) error.message else null,
                        generalError = if (!error.message.contains("email", ignoreCase = true) && !error.message.contains("password", ignoreCase = true)) error.message else null
                    )
                }
            }
        }
    }

    fun signUpWithEmail(onSuccess: () -> Unit = {}) {
        val email = _uiState.value.email
        val name = _uiState.value.displayName
        val password = _uiState.value.password
        val confirmPassword = _uiState.value.confirmPassword

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null, emailError = null, passwordError = null) }
            val result = signUpWithEmailUseCase(email, password, confirmPassword, name)
            result.onSuccess {
                // Signed in: forget what was typed, so the password isn't there after signing out.
                _uiState.value = AuthUiState()
                onSuccess()
            }.onFailure { error, _ ->
                val msg = error.message
                val isMismatch = msg.contains("do not match", ignoreCase = true)
                val isEmail = msg.contains("email", ignoreCase = true) && !isMismatch
                val isWeakPassword = msg.contains("character", ignoreCase = true) && !isMismatch

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        emailError = if (isEmail) msg else null,
                        passwordError = if (isWeakPassword) msg else null,
                        generalError = if (!isEmail && !isWeakPassword) msg else null
                    )
                }
            }
        }
    }

    fun signInAnonymously(onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null) }
            val result = signInAnonymouslyUseCase()
            result.onSuccess {
                // Signed in: forget what was typed, so the password isn't there after signing out.
                _uiState.value = AuthUiState()
                onSuccess()
            }.onFailure { error, _ ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        generalError = ErrorMapper.toUserFriendlyMessage(error)
                    )
                }
            }
        }
    }

    fun signInWithGoogle(activityContext: Context, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null) }
            val result = signInWithGoogleUseCase(activityContext)
            result.onSuccess {
                // Signed in: forget what was typed, so the password isn't there after signing out.
                _uiState.value = AuthUiState()
                onSuccess()
            }.onFailure { error, _ ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        // Closing the account chooser is a choice, not a problem to report.
                        generalError = if (error is AppError.AuthError.SignInCancelled) null else ErrorMapper.toUserFriendlyMessage(error)
                    )
                }
            }
        }
    }

    fun sendPasswordReset() {
        val email = _uiState.value.email
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, generalError = null, resetPasswordSuccess = false) }
            val result = sendPasswordResetUseCase(email)
            result.onSuccess {
                _uiState.update { it.copy(isLoading = false, resetPasswordSuccess = true) }
            }.onFailure { error, _ ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        generalError = ErrorMapper.toUserFriendlyMessage(error)
                    )
                }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            signOutUseCase()
        }
    }

    fun deleteAccount(onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        if (_uiState.value.isLoading) return
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val result = deleteAccountUseCase()
            _uiState.update { it.copy(isLoading = false) }
            result.onSuccess {
                onSuccess()
            }.onFailure { error, _ ->
                onError(ErrorMapper.toUserFriendlyMessage(error))
            }
        }
    }
}
