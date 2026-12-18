package com.knowra.core.firebase.auth

import com.knowra.core.common.AppError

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
