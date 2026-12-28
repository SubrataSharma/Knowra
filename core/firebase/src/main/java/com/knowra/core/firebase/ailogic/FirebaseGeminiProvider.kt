package com.knowra.core.firebase.ailogic

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ContentBlockedException
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.UsageMetadata
import com.google.firebase.ai.type.content
import com.knowra.core.ai.contract.AIException
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.AIResponseChunk
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.ai.contract.TokenUsage
import com.knowra.core.ai.routing.limitFrom
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirebaseGeminiProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelConfig: ModelConfiguration = ModelConfiguration()
) : LLMProvider {

    override val providerId: String = ModelConfiguration.GEMINI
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

        val modelName = request.model ?: modelConfig.getModelForTier(request.tier)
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
        } catch (e: Exception) {
            Log.w(tag, "$modelName failed", e)
            Result.failure(errorOf(e), e)
        }
    }

    override fun generateContentStream(request: AIRequest): Flow<AIResponseChunk> = flow {
        if (!isFirebaseInitialized) {
            throw AIException(AppError.AIError.ProviderUnavailable(providerId, "Firebase is not initialized."))
        }

        val modelName = request.model ?: modelConfig.getModelForTier(request.tier)
        val contents = buildPromptContents(request)
        val generativeModel = createGenerativeModel(modelName, request)

        var usage: TokenUsage? = null
        val grounding = GroundingCollector()

        generativeModel.generateContentStream(contents).catch { e ->
            if (e !is Exception || e is CancellationException) throw e
            Log.w(tag, "$modelName failed", e)
            throw AIException(errorOf(e), e)
        }.collect { chunk ->
            chunk.usageMetadata?.let { usage = it.toTokenUsage(modelName) }
            chunk.candidates.firstOrNull()?.groundingMetadata?.let(grounding::add)
            emit(AIResponseChunk(text = chunk.text.orEmpty(), tokenUsage = usage))
        }

        emit(AIResponseChunk(text = "", isComplete = true, tokenUsage = usage, grounding = grounding.result()))
    }

    /** Thinking and search results are billed too, so they count as well. */
    private fun UsageMetadata.toTokenUsage(modelName: String): TokenUsage {
        val input = promptTokenCount + toolUsePromptTokenCount
        val output = (candidatesTokenCount ?: 0) + thoughtsTokenCount
        return TokenUsage(
            promptTokens = input,
            candidateTokens = output,
            estimatedCostMicros = calculateCostMicros(modelName, input, output)
        )
    }

    override suspend fun countTokens(request: AIRequest): Result<Int> {
        if (!isFirebaseInitialized) {
            return Result.failure(AppError.AIError.ProviderUnavailable(providerId, "Firebase is not initialized."))
        }

        val modelName = request.model ?: modelConfig.getModelForTier(request.tier)
        val contents = buildPromptContents(request)

        return try {
            val generativeModel = createGenerativeModel(modelName, request)
            val countResponse = generativeModel.countTokens(contents)
            Result.success(countResponse.totalTokens)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed to count tokens", e)
            Result.failure(errorOf(e), e)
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
            Result.failure(errorOf(e), e)
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private fun createGenerativeModel(modelName: String, request: AIRequest): com.google.firebase.ai.GenerativeModel {
        val ai = Firebase.ai(
            backend = GenerativeBackend.googleAI(),
            useLimitedUseAppCheckTokens = false
        )

        val toolsList = if (request.enableSearchGrounding) {
            listOf(Tool.googleSearch())
        } else {
            emptyList()
        }

        // Leaves room for thinking, which counts towards the limit.
        val maxTokens = if (request.tier == ModelTier.COMPLEX_RESEARCH) 8192 else 4096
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

    private fun errorOf(e: Exception): AppError {
        val message = e.message.orEmpty()
        val causes = generateSequence<Throwable>(e) { it.cause }.take(6).toList()
        return when {
            causes.any { it is UnknownHostException || it is ConnectException } -> AppError.NetworkError.NoConnection(OFFLINE)
            e is RequestTimeoutException || causes.any { it is SocketTimeoutException } -> AppError.NetworkError.Timeout()
            // Not a refusal: the model ran out of room.
            e is ResponseStoppedException && "MAX_TOKENS" in message ->
                AppError.AIError.InferenceFailed("The answer got too long. Please ask for something smaller.")
            e is PromptBlockedException || e is ResponseStoppedException || e is ContentBlockedException -> AppError.AIError.Blocked()
            e is QuotaExceededException -> limitFrom(message) ?: AppError.AIError.RateLimited()
            else -> limitFrom(message)
                ?: AppError.AIError.ProviderUnavailable(providerId, "Gemini isn't available right now. Try again in a few minutes.")
        }
    }

    /** Prices per million tokens in micro-dollars, from https://ai.google.dev/gemini-api/docs/pricing. Only an estimate. */
    private fun calculateCostMicros(modelName: String, promptTokens: Int, candidateTokens: Int): Long {
        val (input, output) = if ("lite" in modelName) 300_000L to 2_500_000L else 1_500_000L to 7_500_000L
        return (promptTokens * input + candidateTokens * output) / 1_000_000L
    }

    private companion object {
        const val OFFLINE = "There's no internet connection."
    }
}
