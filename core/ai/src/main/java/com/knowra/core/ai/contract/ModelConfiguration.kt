package com.knowra.core.ai.contract

/**
 * Official supported Gemini models for Firebase AI Logic (Gemini Developer API).
 * Source: https://firebase.google.com/docs/ai-logic/models.md.txt
 */
data class ModelConfiguration(
    val conversationModel: String = "gemini-3.8-flash",
    val researchModel: String = "gemini-4-hydrogen",
    val summarizationModel: String = "gemini-3.8-flash",
    val extractionModel: String = "gemini-3.5-flash-lite",
    val maxOutputTokens: Int = 4096
) {
    fun getModelForTier(tier: ModelTier): String = when (tier) {
        ModelTier.EVERYDAY_CONVERSATION -> conversationModel
        ModelTier.COMPLEX_RESEARCH -> researchModel
        ModelTier.SUMMARIZATION -> summarizationModel
        ModelTier.CLASSIFICATION_EXTRACTION -> extractionModel
    }
}
