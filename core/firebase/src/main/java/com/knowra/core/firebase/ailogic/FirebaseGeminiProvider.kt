package com.knowra.core.firebase.ailogic

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FirebaseAIException
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.Tool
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
                modelConfig.summarizationModel,
                modelConfig.extractionModel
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
        val contents = buildPromptContents(request)

        return try {
            val generativeModel = createGenerativeModel(modelName, request)
            val response = generativeModel.generateContent(contents)
            val text = response.text
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(AppError.AIError.InferenceFailed("Received empty response from Gemini."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAIException) {
            Log.e(tag, "Firebase AI Exception during generateContent", e)
            Result.failure(mapFirebaseAiException(e), e)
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
        val contents = buildPromptContents(request)
        val generativeModel = createGenerativeModel(modelName, request)

        var accumulatedPromptTokens = 0
        var accumulatedCandidateTokens = 0

        val stream = generativeModel.generateContentStream(contents)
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

    override suspend fun countTokens(request: AIRequest): Result<Int> {
        if (!isFirebaseInitialized) {
            return Result.failure(AppError.AIError.ProviderUnavailable(providerId, "Firebase is not initialized."))
        }

        val modelName = modelConfig.getModelForTier(request.tier)
        val contents = buildPromptContents(request)

        return try {
            val generativeModel = createGenerativeModel(modelName, request)
            val countResponse = generativeModel.countTokens(contents)
            Result.success(countResponse.totalTokens)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed to count tokens", e)
            Result.failure(ErrorMapper.fromThrowable(e), e)
        }
    }

    override suspend fun analyzeImageResearch(
        prompt: String,
        imageBytes: ByteArray,
        mimeType: String
    ): Result<String> {
        if (!isFirebaseInitialized) {
            return Result.failure(AppError.AIError.ProviderUnavailable(providerId, "Firebase is not initialized."))
        }

        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: return Result.failure(AppError.AIError.InferenceFailed("Failed to decode research image bytes."))

        val modelName = modelConfig.getModelForTier(ModelTier.COMPLEX_RESEARCH)
        val request = AIRequest(prompt = prompt, tier = ModelTier.COMPLEX_RESEARCH)

        return try {
            val generativeModel = createGenerativeModel(modelName, request)
            val content = content {
                image(bitmap)
                text(prompt)
            }
            val response = generativeModel.generateContent(content)
            val text = response.text
            if (!text.isNullOrBlank()) {
                Result.success(text)
            } else {
                Result.failure(AppError.AIError.InferenceFailed("No analysis returned for image."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Image research analysis failed", e)
            Result.failure(ErrorMapper.fromThrowable(e), e)
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private fun createGenerativeModel(modelName: String, request: AIRequest): com.google.firebase.ai.GenerativeModel {
        val ai = Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = true
        )

        // Enable Google Search Grounding for complex research or explicit request
        val toolsList = if (request.tier == ModelTier.COMPLEX_RESEARCH || request.enableSearchGrounding) {
            listOf(Tool.googleSearch())
        } else {
            emptyList()
        }

        val maxTokens = if (request.tier == ModelTier.COMPLEX_RESEARCH) 4096 else 2048
        val config = com.google.firebase.ai.type.generationConfig {
            maxOutputTokens = maxTokens
        }

        return ai.generativeModel(
            modelName = modelName,
            generationConfig = config,
            tools = toolsList,
            systemInstruction = request.systemInstruction?.let { sys -> content { text(sys) } }
        )
    }

    private fun buildPromptContents(request: AIRequest): List<Content> = buildList {
        for (msg in request.history.takeLast(10)) {
            val role = if (msg.role.equals("USER", ignoreCase = true)) "user" else "model"
            add(content(role = role) { text(msg.content) })
        }
        add(content(role = "user") { text(request.prompt) })
    }

    private fun mapFirebaseAiException(e: FirebaseAIException): AppError.AIError {
        val msg = e.message ?: ""
        return when {
            msg.contains("quota", ignoreCase = true) || msg.contains("resource_exhausted", ignoreCase = true) ->
                AppError.AIError.QuotaExceeded()
            msg.contains("blocked", ignoreCase = true) || msg.contains("safety", ignoreCase = true) ->
                AppError.AIError.InferenceFailed("Research request was flagged by model safety filters. Please refine your query.")
            msg.contains("rate", ignoreCase = true) ->
                AppError.AIError.RateLimited()
            else ->
                AppError.AIError.InferenceFailed(msg)
        }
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
