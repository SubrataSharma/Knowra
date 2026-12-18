package com.knowra.core.firebase.ailogic

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.content
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.AIResponseChunk
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.ai.contract.TokenUsage
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.Result
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseGeminiProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelConfig: ModelConfiguration = ModelConfiguration()
) : LLMProvider {

    override val providerId: String = "firebase-gemini"
    override val providerName: String = "Google Gemini via Firebase AI Logic"

    private val tag = "FirebaseGeminiProvider"

    private val isFirebaseInitialized: Boolean
        get() = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    override suspend fun checkAvailability(): ProviderStatus {
        if (!isFirebaseInitialized) {
            return ProviderStatus.Unconfigured
        }
        return ProviderStatus.Ready(
            availableModels = listOf(
                modelConfig.conversationModel,
                modelConfig.researchModel,
                modelConfig.summarizationModel
            )
        )
    }

    override suspend fun generateContent(request: AIRequest): Result<String> {
        if (!isFirebaseInitialized) {
            return Result.failure(
                AppError.AIError.ProviderUnavailable(providerId, "Firebase is not initialized.")
            )
        }

        val modelName = modelConfig.getModelForTier(request.tier)
        val fullPrompt = buildPromptWithHistory(request)

        return try {
            val ai = Firebase.ai(
                backend = GenerativeBackend.googleAI(),
                useLimitedUseAppCheckTokens = true
            )

            val generativeModel = ai.generativeModel(
                modelName = modelName,
                systemInstruction = request.systemInstruction?.let { sys -> content { text(sys) } }
            )

            val response = generativeModel.generateContent(fullPrompt)
            val text = response.text
            if (text != null) {
                Result.success(text)
            } else {
                Result.failure(AppError.AIError.InferenceFailed("Received empty response from Gemini."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Gemini content generation failed", e)
            val appError = ErrorMapper.fromThrowable(e)
            Result.failure(appError, e)
        }
    }

    override fun generateContentStream(request: AIRequest): Flow<AIResponseChunk> = flow {
        if (!isFirebaseInitialized) {
            throw IllegalStateException("Firebase is not initialized. Please ensure google-services.json is configured.")
        }

        val modelName = modelConfig.getModelForTier(request.tier)
        val fullPrompt = buildPromptWithHistory(request)

        val ai = Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        )

        val generativeModel = ai.generativeModel(
            modelName = modelName,
            systemInstruction = request.systemInstruction?.let { sys -> content { text(sys) } }
        )

        var accumulatedPromptTokens = 0
        var accumulatedCandidateTokens = 0

        val stream = generativeModel.generateContentStream(fullPrompt)
        stream.collect { chunk ->
            val chunkText = chunk.text ?: ""
            val usage = chunk.usageMetadata?.let { meta ->
                accumulatedPromptTokens = meta.promptTokenCount ?: accumulatedPromptTokens
                accumulatedCandidateTokens = meta.candidatesTokenCount ?: accumulatedCandidateTokens
                TokenUsage(
                    promptTokens = accumulatedPromptTokens,
                    candidateTokens = accumulatedCandidateTokens,
                    totalTokens = meta.totalTokenCount ?: (accumulatedPromptTokens + accumulatedCandidateTokens),
                    estimatedCostMicros = calculateCostMicros(modelName, accumulatedPromptTokens, accumulatedCandidateTokens)
                )
            }

            if (chunkText.isNotEmpty() || usage != null) {
                emit(AIResponseChunk(text = chunkText, isComplete = false, tokenUsage = usage))
            }
        }

        emit(
            AIResponseChunk(
                text = "",
                isComplete = true,
                tokenUsage = TokenUsage(
                    promptTokens = accumulatedPromptTokens,
                    candidateTokens = accumulatedCandidateTokens,
                    totalTokens = accumulatedPromptTokens + accumulatedCandidateTokens,
                    estimatedCostMicros = calculateCostMicros(modelName, accumulatedPromptTokens, accumulatedCandidateTokens)
                )
            )
        )
    }

    private fun buildPromptWithHistory(request: AIRequest): String {
        if (request.history.isEmpty()) return request.prompt

        val sb = StringBuilder()
        for (msg in request.history.takeLast(6)) {
            val roleName = if (msg.role == "USER") "User" else "Assistant"
            sb.append("$roleName: ${msg.content}\n\n")
        }
        sb.append("User: ${request.prompt}")
        return sb.toString()
    }

    private fun calculateCostMicros(modelName: String, promptTokens: Int, candidateTokens: Int): Long {
        val isPro = modelName.contains("pro", ignoreCase = true)
        val promptRatePerMillion = if (isPro) 1250_000L else 150_000L
        val candidateRatePerMillion = if (isPro) 5000_000L else 600_000L

        val inputCost = (promptTokens.toLong() * promptRatePerMillion) / 1_000_000L
        val outputCost = (candidateTokens.toLong() * candidateRatePerMillion) / 1_000_000L
        return inputCost + outputCost
    }
}
