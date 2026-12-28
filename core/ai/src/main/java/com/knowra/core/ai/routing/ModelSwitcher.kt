package com.knowra.core.ai.routing

import com.knowra.core.ai.contract.AIException
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.AIResponseChunk
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelChoice
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Answers with the best model that is available. A model that is at its limit or doesn't work is left alone for
 * a while, and the next one answers. If no model can search the web, the last resort is an answer from memory.
 */
class ModelSwitcher(
    providers: List<LLMProvider>,
    private val models: ModelConfiguration,
    private val now: () -> Long = System::currentTimeMillis
) : LLMProvider {
    override val providerId = "automatic"
    override val providerName = "The best available model"

    private val providers = providers.associateBy { it.providerId }
    private val main = providers.first()

    /** Search has its own limits, so a model that can't search may still answer. */
    private data class Attempt(val choice: ModelChoice, val withSearch: Boolean)

    private class Rest(val until: Long, val failures: Int, val isLimit: Boolean)

    private val resting = mutableMapOf<Attempt, Rest>()

    override fun generateContentStream(request: AIRequest): Flow<AIResponseChunk> = flow {
        var firstError: AIException? = null
        for (attempt in available(request)) {
            var hasStarted = false
            try {
                val isFromMemory = request.enableSearchGrounding && !attempt.withSearch
                providerOf(attempt).generateContentStream(attempt.applyTo(request)).collect { chunk ->
                    hasStarted = hasStarted || chunk.text.isNotBlank()
                    // Found out before anything is shown, so another model can still take over.
                    if (chunk.isComplete && !hasStarted) {
                        throw AIException(AppError.AIError.InferenceFailed("The AI sent an empty answer. Please try again."))
                    }
                    emit(chunk.copy(modelName = attempt.choice.name, isFromMemory = isFromMemory))
                }
                worked(attempt)
                return@flow
            } catch (e: AIException) {
                failed(attempt, e.error)
                // Text that is already on the screen can't be swapped for another model's.
                if (hasStarted || !anotherModelMayHelp(e.error)) throw e
                firstError = firstError ?: e
            }
        }
        throw AIException(limitReached(request) ?: firstError?.error ?: unavailable(), firstError)
    }

    override suspend fun generateContent(request: AIRequest): Result<String> {
        var firstFailure: Result.Failure? = null
        for (attempt in available(request)) {
            when (val result = providerOf(attempt).generateContent(attempt.applyTo(request))) {
                is Result.Failure -> {
                    failed(attempt, result.error)
                    if (!anotherModelMayHelp(result.error)) return result
                    firstFailure = firstFailure ?: result
                }
                else -> return result.also { worked(attempt) }
            }
        }
        return Result.failure(limitReached(request) ?: firstFailure?.error ?: unavailable(), firstFailure?.cause)
    }

    override suspend fun checkAvailability(): ProviderStatus = main.checkAvailability()
    override suspend fun countTokens(request: AIRequest): Result<Int> = main.countTokens(request)
    override suspend fun analyzeImageResearch(prompt: String, imageBytes: ByteArray, mimeType: String): Result<String> =
        main.analyzeImageResearch(prompt, imageBytes, mimeType)

    private fun providerOf(attempt: Attempt) = providers.getValue(attempt.choice.providerId)

    private fun Attempt.applyTo(request: AIRequest) = request.copy(
        model = choice.model,
        enableSearchGrounding = withSearch,
        systemInstruction = if (request.enableSearchGrounding && !withSearch) {
            request.systemInstruction.orEmpty() + NO_SEARCH
        } else request.systemInstruction
    )

    private fun attempts(request: AIRequest): List<Attempt> {
        val choices = models.choicesFor(request.tier).filter { it.providerId in providers }
        if (!request.enableSearchGrounding) return choices.map { Attempt(it, withSearch = false) }
        val fromMemory = choices.filter { it.providerId == ModelConfiguration.GEMINI && !request.requiresSearch }
        return choices.map { Attempt(it, withSearch = true) } + fromMemory.map { Attempt(it, withSearch = false) }
    }

    @Synchronized
    private fun available(request: AIRequest) = attempts(request).filter { (resting[it]?.until ?: 0) <= now() }

    @Synchronized
    private fun worked(attempt: Attempt) {
        resting -= attempt
    }

    /** Rests longer each time, so that a model that never works doesn't slow down every question. */
    @Synchronized
    private fun failed(attempt: Attempt, error: AppError) {
        val failures = (resting[attempt]?.failures ?: 0) + 1
        val growing = (FIRST_REST_MS shl (failures - 1).coerceAtMost(4)).coerceAtMost(LONG_REST_MS)
        val rest = when (error) {
            is AppError.AIError.RateLimited -> maxOf(error.retryAfterMs ?: 0, growing).coerceAtMost(MAX_REST_MS)
            is AppError.AIError.QuotaExceeded -> LONG_REST_MS
            is AppError.AIError.ProviderUnavailable, is AppError.NetworkError.ServerError, is AppError.NetworkError.Timeout -> growing
            // The question or the connection was the problem, not the model.
            else -> return
        }
        val isLimit = error is AppError.AIError.RateLimited || error is AppError.AIError.QuotaExceeded
        resting[attempt] = Rest(now() + rest, failures, isLimit)
    }

    private fun anotherModelMayHelp(error: AppError) =
        error !is AppError.NetworkError.NoConnection && error !is AppError.AIError.Blocked

    /** Null if something other than a limit stopped the models. */
    @Synchronized
    private fun limitReached(request: AIRequest): AppError? {
        val rests = attempts(request).mapNotNull { resting[it] }.filter { it.until > now() }
        if (rests.none { it.isLimit }) return null
        val waitMs = rests.minOf { it.until } - now()
        val minutes = (waitMs + 59_999) / 60_000
        val wait = if (minutes <= 1) "a minute" else "$minutes minutes"
        return AppError.AIError.RateLimited(waitMs, "Every AI model is at its limit right now. Try again in about $wait.")
    }

    private fun unavailable() = AppError.AIError.ProviderUnavailable(providerId, "No AI model is available right now. Try again in a few minutes.")

    private companion object {
        const val FIRST_REST_MS = 60_000L
        const val LONG_REST_MS = 15 * 60_000L
        const val MAX_REST_MS = 60 * 60_000L
        const val NO_SEARCH = "\nYou can't search the web right now. Answer from what you know, and say which parts may be out of date."
    }
}

/** Reads Google's reason for a refused request. Null if it isn't about a limit. */
fun limitFrom(message: String): AppError.AIError? {
    val isLimit = listOf("quota", "resource_exhausted", "resource exhausted", "resource has been exhausted", "rate limit", "too many requests")
        .any { message.contains(it, ignoreCase = true) }
    if (!isLimit) return null
    if (message.contains("PerDay", ignoreCase = true) || message.contains("per day", ignoreCase = true)) {
        return AppError.AIError.QuotaExceeded()
    }
    val seconds = Regex("""retry in ([\d.]+)s""", RegexOption.IGNORE_CASE).find(message)?.groupValues?.get(1)?.toDoubleOrNull()
    return AppError.AIError.RateLimited(retryAfterMs = seconds?.let { (it * 1000).toLong() })
}
