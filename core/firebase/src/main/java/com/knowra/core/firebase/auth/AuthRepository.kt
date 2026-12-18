package com.knowra.core.firebase.auth

import com.knowra.core.common.Result
import kotlinx.coroutines.flow.StateFlow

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
