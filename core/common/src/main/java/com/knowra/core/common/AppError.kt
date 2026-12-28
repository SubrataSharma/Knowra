package com.knowra.core.common

/**
 * Domain-level typed error hierarchy.
 * Never leaks raw infrastructure or SDK exception types into presentation.
 */
sealed interface AppError {
    val message: String

    sealed interface AuthError : AppError {
        data class InvalidCredentials(override val message: String = "Invalid email or password.") : AuthError
        data class UserNotFound(override val message: String = "No account found with this email.") : AuthError
        data class EmailAlreadyInUse(override val message: String = "An account with this email already exists.") : AuthError
        data class WeakPassword(override val message: String = "Password must be at least 6 characters.") : AuthError
        data class OperationNotAllowed(override val message: String = "This sign-in method is not enabled.") : AuthError
        data class Unauthenticated(override val message: String = "User is not authenticated.") : AuthError
        data class RequiresRecentLogin(override val message: String = "Please re-authenticate with your password to complete this action.") : AuthError
        data class AccountLinkFailed(override val message: String = "Failed to link credential with existing account.") : AuthError
        data class SignInCancelled(override val message: String = "Sign-in was cancelled.") : AuthError
        data class GenericAuthFailure(override val message: String) : AuthError
    }

    sealed interface AIError : AppError {
        data class ProviderUnavailable(val providerId: String, override val message: String = "AI provider $providerId is unavailable.") : AIError
        data class QuotaExceeded(override val message: String = "Today's AI limit is reached. It starts again tomorrow.") : AIError
        data class GenerationCancelled(override val message: String = "Research synthesis was stopped by user.") : AIError
        data class InferenceFailed(override val message: String, val statusCode: Int? = null) : AIError
        /** The question itself was refused, so another model won't help. */
        data class Blocked(override val message: String = "The AI didn't want to answer that. Try asking in another way.") : AIError
        data class RateLimited(val retryAfterMs: Long? = null, override val message: String = "Rate limit reached. Please wait a moment.") : AIError
        data class InvalidResponseFormat(override val message: String = "Unable to parse structured research synthesis.") : AIError
    }

    sealed interface NetworkError : AppError {
        data class NoConnection(override val message: String = "No network connection. Operating in local vault mode.") : NetworkError
        data class Timeout(override val message: String = "Request timed out. Please retry.") : NetworkError
        data class ServerError(val code: Int, override val message: String = "Server error ($code).") : NetworkError
    }

    sealed interface DatabaseError : AppError {
        data class RecordNotFound(override val message: String = "Requested research record not found.") : DatabaseError
        data class ScopedAccessViolation(override val message: String = "Access denied: record does not belong to active user.") : DatabaseError
        data class PersistenceFailed(override val message: String = "Failed to persist record to local database.") : DatabaseError
    }

    data class Unknown(override val message: String, val cause: Throwable? = null) : AppError
}
