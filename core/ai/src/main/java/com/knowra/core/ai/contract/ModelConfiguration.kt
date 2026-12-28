package com.knowra.core.ai.contract

/** A model, and the [LLMProvider] that runs it. */
data class ModelChoice(val providerId: String, val model: String, val name: String)

/**
 * Which models answer, from best to simplest. [com.knowra.core.ai.routing.ModelSwitcher] uses the first one
 * that is available.
 * Gemini models: https://firebase.google.com/docs/ai-logic/models.md.txt
 */
data class ModelConfiguration(
    val conversationModel: String = "gemini-3.8-flash",
    val researchModel: String = "gemini-4-hydrogen",
    val summarizationModel: String = "gemini-3.8-flash",
    val extractionModel: String = "gemini-3.5-flash-lite"
) {
    fun getModelForTier(tier: ModelTier): String = when (tier) {
        ModelTier.EVERYDAY_CONVERSATION -> conversationModel
        ModelTier.COMPLEX_RESEARCH -> researchModel
        ModelTier.SUMMARIZATION -> summarizationModel
        ModelTier.CLASSIFICATION_EXTRACTION -> extractionModel
    }

    fun choicesFor(tier: ModelTier): List<ModelChoice> = when (tier) {
        ModelTier.COMPLEX_RESEARCH -> listOf(gemini(researchModel), GROK, gemini(conversationModel), gemini(extractionModel))
        ModelTier.EVERYDAY_CONVERSATION, ModelTier.SUMMARIZATION ->
            listOf(gemini(getModelForTier(tier)), gemini(researchModel), GROK, gemini(extractionModel))
        ModelTier.CLASSIFICATION_EXTRACTION -> listOf(gemini(extractionModel), gemini(conversationModel))
    }.distinct()

    companion object {
        const val GEMINI = "firebase-gemini"
        const val XAI = "xai-grok"

        /** The model itself is chosen in functions/grok.js, so it can change without an app update. */
        val GROK = ModelChoice(XAI, model = "grok", name = "Grok")

        /** "gemini-3.8-flash" is shown as "Gemini 3.8 Flash". */
        fun gemini(model: String) = ModelChoice(
            GEMINI, model, model.split('-').joinToString(" ") { part -> part.replaceFirstChar(Char::uppercase) }
        )
    }
}
