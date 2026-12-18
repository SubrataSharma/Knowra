package com.knowra.core.ai.contract

data class ModelConfiguration(
    val conversationModel: String = "gemini-2.5-flash",
    val researchModel: String = "gemini-2.5-pro",
    val summarizationModel: String = "gemini-2.5-flash",
    val extractionModel: String = "gemini-2.5-flash",
    val maxOutputTokens: Int = 4096
) {
    fun getModelForTier(tier: ModelTier): String = when (tier) {
        ModelTier.EVERYDAY_CONVERSATION -> conversationModel
        ModelTier.COMPLEX_RESEARCH -> researchModel
        ModelTier.SUMMARIZATION -> summarizationModel
        ModelTier.CLASSIFICATION_EXTRACTION -> extractionModel
    }
}
