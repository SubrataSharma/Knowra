package com.knowra.core.common

sealed interface Result<out T> {
    data class Success<out T>(val data: T) : Result<T>
    data class Failure(val error: AppError, val cause: Throwable? = null) : Result<Nothing>
    data object Loading : Result<Nothing>

    companion object {
        fun <T> success(data: T): Result<T> = Success(data)
        fun failure(error: AppError, cause: Throwable? = null): Result<Nothing> = Failure(error, cause)
        fun failure(message: String, cause: Throwable? = null): Result<Nothing> =
            Failure(AppError.Unknown(message, cause), cause)
    }
}

val <T> Result<T>.isSuccess: Boolean get() = this is Result.Success
val <T> Result<T>.isFailure: Boolean get() = this is Result.Failure
val <T> Result<T>.isLoading: Boolean get() = this is Result.Loading

fun <T> Result<T>.getOrNull(): T? = when (this) {
    is Result.Success -> data
    else -> null
}

fun <T> Result<T>.getOrDefault(defaultValue: T): T = when (this) {
    is Result.Success -> data
    else -> defaultValue
}

inline fun <T, R> Result<T>.map(transform: (T) -> R): Result<R> = when (this) {
    is Result.Success -> Result.Success(transform(data))
    is Result.Failure -> this
    is Result.Loading -> Result.Loading
}

inline fun <T> Result<T>.onSuccess(action: (value: T) -> Unit): Result<T> {
    if (this is Result.Success) action(data)
    return this
}

inline fun <T> Result<T>.onFailure(action: (error: AppError, cause: Throwable?) -> Unit): Result<T> {
    if (this is Result.Failure) action(error, cause)
    return this
}
