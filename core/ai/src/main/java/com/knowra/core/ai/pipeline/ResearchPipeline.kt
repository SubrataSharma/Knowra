package com.knowra.core.ai.pipeline

import com.knowra.core.ai.contract.AIHistoryMessage
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.parsing.AIResponseParser
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.common.getOrNull
import javax.inject.Inject

class ResearchPipeline @Inject constructor(
    private val llmProvider: LLMProvider
) {
    /**
     * Extracts structured research data from raw scientific text.
     */
    suspend fun extractResearch(rawText: String, topicContext: String): Result<ExtractedResearch> {
        val prompt = """
            Analyze the following raw research text in the context of "$topicContext".
            Extract the primary claim, summary, and citations. Format the response strictly using markdown headers:
            
            ## Direct Answer
            (A one-sentence primary claim)
            
            ## Detailed Explanation
            (A 2-3 paragraph summary of the methodology and findings)
            
            ### Sources
            [1]: (Publisher) - (Title)
            
            Raw Text:
            $rawText
        """.trimIndent()

        val request = AIRequest(
            prompt = prompt,
            tier = ModelTier.CLASSIFICATION_EXTRACTION
        )

        val result = llmProvider.generateContent(request)
        return when (result) {
            is Result.Success -> {
                val parsed = AIResponseParser.parse(result.data)
                if (parsed.directAnswer.isBlank()) {
                    Result.failure(AppError.AIError.InvalidResponseFormat("Failed to extract claim."))
                } else {
                    Result.success(
                        ExtractedResearch(
                            claim = parsed.directAnswer,
                            summary = parsed.detailedExplanation,
                            citations = parsed.citations.map { it.title },
                            evidenceStatus = parsed.evidenceStatus.name
                        )
                    )
                }
            }
            is Result.Failure -> Result.failure(result.error, result.cause)
            is Result.Loading -> Result.Loading
        }
    }

    /**
     * Uses LLM classification to detect if a new claim is semantically identical
     * to any existing development, mitigating database duplication.
     */
    suspend fun isDuplicate(newClaim: String, existingClaims: List<String>): Boolean {
        if (existingClaims.isEmpty()) return false

        val prompt = """
            You are a deduplication engine. Determine if the 'New Claim' is semantically identical or fully subsumed by any of the 'Existing Claims'.
            Return ONLY 'true' if it is a duplicate, or 'false' if it contains novel research findings.
            
            New Claim: $newClaim
            
            Existing Claims:
            ${existingClaims.joinToString("\n- ", "- ")}
        """.trimIndent()

        val request = AIRequest(
            prompt = prompt,
            tier = ModelTier.CLASSIFICATION_EXTRACTION
        )

        val responseText = llmProvider.generateContent(request).getOrNull()?.trim()?.lowercase() ?: "false"
        return responseText.contains("true")
    }
}

data class ExtractedResearch(
    val claim: String,
    val summary: String,
    val citations: List<String>,
    val evidenceStatus: String
)
