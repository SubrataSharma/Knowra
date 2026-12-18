package com.knowra.core.ai

import com.knowra.core.ai.context.ContextManager
import com.knowra.core.ai.contract.AIHistoryMessage
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ModelTier
import org.junit.Assert.assertEquals
import org.junit.Test

class ContextManagerTest {

    private val contextManager = ContextManager(maxTurns = 4)

    @Test
    fun compactHistory_exceedingMaxTurns_retainsMostRecent() {
        val messages = (1..10).map { i ->
            AIHistoryMessage(
                role = if (i % 2 == 1) "USER" else "ASSISTANT",
                content = "Message $i"
            )
        }

        val compacted = contextManager.compactHistory(messages)

        assertEquals(4, compacted.size)
        assertEquals("Message 7", compacted[0].content)
        assertEquals("Message 10", compacted[3].content)
    }

    @Test
    fun modelConfiguration_routesTiersCorrectly() {
        val config = ModelConfiguration(
            conversationModel = "gemini-2.5-flash",
            researchModel = "gemini-2.5-pro",
            summarizationModel = "gemini-2.5-flash",
            extractionModel = "gemini-2.5-flash"
        )

        assertEquals("gemini-2.5-flash", config.getModelForTier(ModelTier.EVERYDAY_CONVERSATION))
        assertEquals("gemini-2.5-pro", config.getModelForTier(ModelTier.COMPLEX_RESEARCH))
        assertEquals("gemini-2.5-flash", config.getModelForTier(ModelTier.SUMMARIZATION))
        assertEquals("gemini-2.5-flash", config.getModelForTier(ModelTier.CLASSIFICATION_EXTRACTION))
    }
}
