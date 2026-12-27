package com.knowra.core.ai.contract

import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import kotlinx.coroutines.flow.Flow

sealed interface ProviderStatus {
    data class Ready(val availableModels: List<String>) : ProviderStatus
    data class Unavailable(val error: AppError.AIError) : ProviderStatus
    data object Unconfigured : ProviderStatus
}

data class TokenUsage(
    val promptTokens: Int = 0,
    val candidateTokens: Int = 0,
    val totalTokens: Int = promptTokens + candidateTokens,
    val estimatedCostMicros: Long = 0L
)

data class AIResponseChunk(
    val text: String,
    val isComplete: Boolean = false,
    /** Counts everything used so far, so the last one received is the total. */
    val tokenUsage: TokenUsage? = null,
    /** What Google Search found. Sent with the last chunk, and null if the model didn't search. */
    val grounding: SearchGrounding? = null
)

data class AIHistoryMessage(
    val role: String,
    val content: String
)

data class AIRequest(
    val prompt: String,
    val history: List<AIHistoryMessage> = emptyList(),
    val systemInstruction: String? = null,
    val tier: ModelTier = ModelTier.EVERYDAY_CONVERSATION,
    val enableSearchGrounding: Boolean = false
)

interface LLMProvider {
    val providerId: String
    val providerName: String

    suspend fun checkAvailability(): ProviderStatus
    suspend fun generateContent(request: AIRequest): Result<String>
    fun generateContentStream(request: AIRequest): Flow<AIResponseChunk>
    suspend fun countTokens(request: AIRequest): Result<Int>
    suspend fun analyzeImageResearch(prompt: String, imageBytes: ByteArray, mimeType: String): Result<String>
}
