package com.knowra.core.common.extensions

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.pow
import kotlin.random.Random

suspend fun <T> retryWithExponentialBackoff(
    times: Int = 3,
    initialDelayMs: Long = 500L,
    factor: Double = 2.0,
    maxDelayMs: Long = 5000L,
    block: suspend () -> T
): Result<T> = runCatching {
    var currentDelay = initialDelayMs
    for (attempt in 1..times) {
        try {
            return Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (attempt == times) throw e
            val jitter = Random.nextLong(0, (currentDelay / 4).coerceAtLeast(1))
            delay(currentDelay + jitter)
            currentDelay = (currentDelay * factor).toLong().coerceAtMost(maxDelayMs)
        }
    }
    throw IllegalStateException("Exhausted retries")
}
