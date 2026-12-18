package com.knowra.core.common

object ErrorMapper {

    fun toUserFriendlyMessage(error: AppError): String = error.message

    fun fromThrowable(throwable: Throwable): AppError {
        val msg = throwable.message ?: ""
        return when {
            msg.contains("network", ignoreCase = true) || msg.contains("unable to resolve host", ignoreCase = true) ->
                AppError.NetworkError.NoConnection()
            msg.contains("timeout", ignoreCase = true) ->
                AppError.NetworkError.Timeout()
            msg.contains("quota", ignoreCase = true) || msg.contains("resource_exhausted", ignoreCase = true) ->
                AppError.AIError.QuotaExceeded()
            msg.contains("cancel", ignoreCase = true) ->
                AppError.AIError.GenerationCancelled()
            msg.contains("password", ignoreCase = true) && msg.contains("character", ignoreCase = true) ->
                AppError.AuthError.WeakPassword()
            msg.contains("user-not-found", ignoreCase = true) ->
                AppError.AuthError.UserNotFound()
            msg.contains("email-already-in-use", ignoreCase = true) ->
                AppError.AuthError.EmailAlreadyInUse()
            msg.contains("invalid-credential", ignoreCase = true) || msg.contains("wrong-password", ignoreCase = true) ->
                AppError.AuthError.InvalidCredentials()
            msg.contains("recent-login", ignoreCase = true) ->
                AppError.AuthError.RequiresRecentLogin()
            msg.contains("operation-not-allowed", ignoreCase = true) || msg.contains("admin-restricted", ignoreCase = true) ->
                AppError.AuthError.OperationNotAllowed()
            else ->
                AppError.Unknown(throwable.localizedMessage ?: "An unexpected error occurred.", throwable)
        }
    }
}
