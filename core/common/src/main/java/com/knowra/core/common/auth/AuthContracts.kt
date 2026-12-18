package com.knowra.core.common.auth

import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import kotlinx.coroutines.flow.StateFlow

data class AuthUser(
    val id: String,
    val email: String?,
    val displayName: String?,
    val isAnonymous: Boolean = false,
    val photoUrl: String? = null
)

sealed interface AuthState {
    data object Initializing : AuthState
    data object Unauthenticated : AuthState
    data object Authenticating : AuthState
    data class Authenticated(val user: AuthUser) : AuthState
    data class Anonymous(val user: AuthUser) : AuthState
    data class AuthenticationError(val error: AppError, val cause: Throwable? = null) : AuthState
}

interface AuthRepository {
    val authState: StateFlow<AuthState>

    fun getCurrentUserId(): String?
    fun getCurrentUser(): AuthUser?
    fun isAuthenticated(): Boolean

    suspend fun signInWithEmail(email: String, password: String): Result<AuthUser>
    suspend fun signUpWithEmail(email: String, password: String, displayName: String): Result<AuthUser>
    suspend fun signInAnonymously(): Result<AuthUser>
    suspend fun signInWithGoogle(idToken: String): Result<AuthUser>
    suspend fun linkAnonymousAccountWithEmail(email: String, password: String): Result<AuthUser>
    suspend fun sendPasswordReset(email: String): Result<Unit>
    suspend fun signOut(): Result<Unit>
    suspend fun deleteAccount(passwordForReauth: String? = null): Result<Unit>
    suspend fun getIdToken(forceRefresh: Boolean = false): Result<String>
}
