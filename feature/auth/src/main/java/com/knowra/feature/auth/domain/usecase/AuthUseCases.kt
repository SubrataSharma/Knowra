package com.knowra.feature.auth.domain.usecase

import android.content.Context
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.firebase.auth.AuthRepository
import com.knowra.core.firebase.auth.AuthState
import com.knowra.core.firebase.auth.AuthUser
import com.knowra.core.firebase.auth.GoogleSignInManager
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

class ObserveAuthStateUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    operator fun invoke(): StateFlow<AuthState> = authRepository.authState
}

class SignInWithEmailUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(email: String, password: String): Result<AuthUser> {
        val trimmedEmail = email.trim()
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$")
        if (!emailRegex.matches(trimmedEmail)) {
            return Result.failure(AppError.AuthError.InvalidCredentials("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(AppError.AuthError.WeakPassword())
        }
        return authRepository.signInWithEmail(trimmedEmail, password)
    }
}

class SignUpWithEmailUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String
    ): Result<AuthUser> {
        val trimmedEmail = email.trim()
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$")
        if (!emailRegex.matches(trimmedEmail)) {
            return Result.failure(AppError.AuthError.InvalidCredentials("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(AppError.AuthError.WeakPassword())
        }
        if (password != confirmPassword) {
            return Result.failure(AppError.AuthError.InvalidCredentials("Passwords do not match."))
        }
        return authRepository.signUpWithEmail(trimmedEmail, password, displayName.trim())
    }
}

class SignInAnonymouslyUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Result<AuthUser> {
        return authRepository.signInAnonymously()
    }
}

class SignInWithGoogleUseCase @Inject constructor(
    private val googleSignInManager: GoogleSignInManager
) {
    suspend operator fun invoke(activityContext: Context): Result<AuthUser> {
        return googleSignInManager.signIn(activityContext)
    }
}

class SendPasswordResetUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(email: String): Result<Unit> {
        val trimmedEmail = email.trim()
        val emailRegex = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\$")
        if (!emailRegex.matches(trimmedEmail)) {
            return Result.failure(AppError.AuthError.InvalidCredentials("Please enter a valid email address."))
        }
        return authRepository.sendPasswordReset(trimmedEmail)
    }
}

class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleSignInManager: GoogleSignInManager
) {
    suspend operator fun invoke(): Result<Unit> {
        googleSignInManager.clearCredentialState()
        return authRepository.signOut()
    }
}

class DeleteAccountUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val googleSignInManager: GoogleSignInManager
) {
    suspend operator fun invoke(passwordForReauth: String? = null): Result<Unit> {
        val result = authRepository.deleteAccount(passwordForReauth)
        if (result is Result.Success) googleSignInManager.clearCredentialState()
        return result
    }
}
