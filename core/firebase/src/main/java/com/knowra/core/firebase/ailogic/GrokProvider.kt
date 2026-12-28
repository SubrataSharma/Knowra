package com.knowra.core.firebase.ailogic

import android.util.Log
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code
import com.knowra.core.ai.contract.AIException
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.AIResponseChunk
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.ai.contract.TokenUsage
import com.knowra.core.ai.parsing.GrokAnswer
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import java.net.ConnectException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Asks Grok through the "askGrok" Firebase Function (see functions/), which keeps the xAI key off the phone.
 * If the function isn't set up, this fails and the next model answers.
 */
@Singleton
class GrokProvider @Inject constructor() : LLMProvider {
    override val providerId = ModelConfiguration.XAI
    override val providerName = "xAI Grok via Firebase Functions"

    /** The answer comes in one piece. */
    override fun generateContentStream(request: AIRequest): Flow<AIResponseChunk> = flow {
        val answer = try {
            ask(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("GrokProvider", "Grok failed", e)
            throw AIException(errorOf(e), e)
        }
        val parsed = GrokAnswer(answer["text"] as? String ?: "", (answer["sources"] as? List<*>).orEmpty().filterIsInstance<String>())
        val usage = TokenUsage(
            promptTokens = answer.int("inputTokens"),
            candidateTokens = answer.int("outputTokens"),
            estimatedCostMicros = answer.int("costMicros").toLong()
        )
        emit(AIResponseChunk(text = parsed.text, tokenUsage = usage))
        emit(AIResponseChunk(text = "", isComplete = true, tokenUsage = usage, grounding = parsed.grounding))
    }

    private suspend fun ask(request: AIRequest): Map<*, *> {
        val data = mapOf(
            "question" to request.prompt,
            // Google's terms don't allow passing on answers from Google Search, so Grok only gets the questions.
            "earlierQuestions" to request.history.filter { it.role.equals("USER", ignoreCase = true) }.takeLast(5).map { it.content },
            "instructions" to request.systemInstruction.orEmpty()
        )
        val result = FirebaseFunctions.getInstance().getHttpsCallable("askGrok")
            .withTimeout(120, TimeUnit.SECONDS)
            .call(data).await()
        return result.getData() as Map<*, *>
    }

    private fun Map<*, *>.int(key: String) = (this[key] as? Number)?.toInt() ?: 0

    private fun errorOf(e: Exception): AppError {
        val causes = generateSequence<Throwable>(e) { it.cause }.take(6)
        val functionError = e as? FirebaseFunctionsException
        return when {
            causes.any { it is UnknownHostException || it is ConnectException } ->
                AppError.NetworkError.NoConnection("There's no internet connection.")
            functionError?.code == Code.RESOURCE_EXHAUSTED ->
                if (functionError.details == "day") AppError.AIError.QuotaExceeded() else AppError.AIError.RateLimited()
            functionError?.code == Code.DEADLINE_EXCEEDED -> AppError.NetworkError.Timeout()
            else -> AppError.AIError.ProviderUnavailable(providerId, "Grok isn't available right now.")
        }
    }

    override suspend fun checkAvailability(): ProviderStatus = ProviderStatus.Ready(listOf(ModelConfiguration.GROK.model))

    override suspend fun generateContent(request: AIRequest): Result<String> = notSupported()
    override suspend fun countTokens(request: AIRequest): Result<Int> = notSupported()
    override suspend fun analyzeImageResearch(prompt: String, imageBytes: ByteArray, mimeType: String): Result<String> =
        notSupported()

    private fun <T> notSupported(): Result<T> =
        Result.failure(AppError.AIError.ProviderUnavailable(providerId, "Grok is only used to answer questions."))
}
