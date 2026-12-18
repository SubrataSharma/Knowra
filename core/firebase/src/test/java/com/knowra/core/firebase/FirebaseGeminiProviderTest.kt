package com.knowra.core.firebase

import android.content.ContextWrapper
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.firebase.ailogic.FirebaseGeminiProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FirebaseGeminiProviderTest {

    private lateinit var provider: FirebaseGeminiProvider
    private val modelConfig = ModelConfiguration(
        conversationModel = "gemini-2.5-flash",
        researchModel = "gemini-2.5-pro",
        summarizationModel = "gemini-2.5-flash",
        extractionModel = "gemini-2.5-flash"
    )

    @Before
    fun setUp() {
        val mockContext = object : ContextWrapper(null) {}
        provider = FirebaseGeminiProvider(mockContext, modelConfig)
    }

    @Test
    fun providerMetadata_isAccurate() {
        assertEquals("firebase-gemini", provider.providerId)
        assertEquals("Google Gemini via Firebase AI Logic", provider.providerName)
    }

    @Test
    fun checkAvailability_whenFirebaseNotInitialized_returnsUnconfigured() = runTest {
        val status = provider.checkAvailability()
        assertEquals(ProviderStatus.Unconfigured, status)
    }

    @Test
    fun modelRouting_mapsAllFourTiersCorrectly() {
        assertEquals("gemini-2.5-flash", modelConfig.getModelForTier(ModelTier.EVERYDAY_CONVERSATION))
        assertEquals("gemini-2.5-pro", modelConfig.getModelForTier(ModelTier.COMPLEX_RESEARCH))
        assertEquals("gemini-2.5-flash", modelConfig.getModelForTier(ModelTier.SUMMARIZATION))
        assertEquals("gemini-2.5-flash", modelConfig.getModelForTier(ModelTier.CLASSIFICATION_EXTRACTION))
    }

    @Test
    fun generateContent_whenFirebaseNotInitialized_returnsTypedProviderUnavailable() = runTest {
        val request = AIRequest(prompt = "Explain quantum computing", tier = ModelTier.COMPLEX_RESEARCH)
        val result = provider.generateContent(request)

        assertTrue(result is com.knowra.core.common.Result.Failure)
        val failure = result as com.knowra.core.common.Result.Failure
        assertTrue(failure.error is com.knowra.core.common.AppError.AIError.ProviderUnavailable)
    }

    @Test
    fun countTokens_whenFirebaseNotInitialized_returnsTypedFailure() = runTest {
        val request = AIRequest(prompt = "Test token budget", tier = ModelTier.EVERYDAY_CONVERSATION)
        val result = provider.countTokens(request)

        assertTrue(result is com.knowra.core.common.Result.Failure)
    }
}
