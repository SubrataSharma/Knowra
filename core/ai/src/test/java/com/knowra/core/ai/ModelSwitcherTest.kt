package com.knowra.core.ai

import com.knowra.core.ai.contract.AIException
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.AIResponseChunk
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelConfiguration
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.ai.routing.ModelSwitcher
import com.knowra.core.ai.routing.limitFrom
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSwitcherTest {
    private var now = 0L
    private val asked = mutableListOf<String>()
    private val errors = mutableMapOf<String, AppError>()
    private var textBeforeError = ""

    /** Named like "gemini-3.8-flash", or "gemini-3.8-flash without search". */
    private fun provider(id: String) = object : LLMProvider {
        override val providerId = id
        override val providerName = id
        private fun nameOf(request: AIRequest) = request.model + if (request.enableSearchGrounding) "" else " without search"
        override fun generateContentStream(request: AIRequest) = flow {
            val name = nameOf(request).also { asked += it }
            val error = errors[name]
            if (error != null) {
                emit(AIResponseChunk(textBeforeError))
                throw AIException(error)
            }
            emit(AIResponseChunk("Hello"))
            emit(AIResponseChunk("", isComplete = true))
        }
        override suspend fun generateContent(request: AIRequest): Result<String> {
            val name = nameOf(request).also { asked += it }
            return errors[name]?.let { Result.failure(it) } ?: Result.success(name)
        }
        override suspend fun checkAvailability() = ProviderStatus.Unconfigured
        override suspend fun countTokens(request: AIRequest): Result<Int> = Result.success(1)
        override suspend fun analyzeImageResearch(prompt: String, imageBytes: ByteArray, mimeType: String) = Result.success("")
    }

    private val switcher = ModelSwitcher(
        listOf(provider(ModelConfiguration.GEMINI), provider(ModelConfiguration.XAI)), ModelConfiguration()
    ) { now }
    private val question = AIRequest("Why?", tier = ModelTier.COMPLEX_RESEARCH, enableSearchGrounding = true)
    private val searching = listOf("gemini-4-hydrogen", "grok", "gemini-3.8-flash", "gemini-3.5-flash-lite")

    private suspend fun ask(request: AIRequest = question): AIResponseChunk {
        asked.clear()
        return switcher.generateContentStream(request).toList().last()
    }

    private suspend fun errorOf(request: AIRequest = question): AppError =
        try { ask(request); throw AssertionError("There was an answer") } catch (e: AIException) { e.error }

    @Test
    fun theBestModelAnswers_andTheNextOneWhenItIsAtItsLimit() = runTest {
        assertEquals("Gemini 4 Hydrogen", ask().modelName)

        errors["gemini-4-hydrogen"] = AppError.AIError.RateLimited(retryAfterMs = 90_000)
        assertEquals("Grok", ask().modelName)
        assertEquals(listOf("gemini-4-hydrogen", "grok"), asked)

        ask()
        assertEquals("A resting model isn't asked", listOf("grok"), asked)

        errors.clear()
        now = 90_000
        assertEquals("Gemini 4 Hydrogen", ask().modelName)
    }

    @Test
    fun whenNoModelCanSearch_theAnswerIsMarkedAsFromMemory() = runTest {
        searching.forEach { errors[it] = AppError.AIError.RateLimited() }
        val answer = ask()
        assertTrue(answer.isFromMemory)
        assertEquals(searching + "gemini-4-hydrogen without search", asked)

        ask()
        assertEquals(listOf("gemini-4-hydrogen without search"), asked)

        val briefing = question.copy(requiresSearch = true)
        assertTrue(errorOf(briefing) is AppError.AIError.RateLimited)
        assertTrue(asked.isEmpty())
    }

    @Test
    fun aModelThatKeepsFailing_restsLongerEachTime() = runTest {
        errors["gemini-4-hydrogen"] = AppError.AIError.RateLimited()
        ask()
        now += 60_000
        ask()
        assertTrue("gemini-4-hydrogen" in asked)
        now += 60_000
        ask()
        assertTrue("gemini-4-hydrogen" !in asked)
        now += 60_000
        ask()
        assertTrue("gemini-4-hydrogen" in asked)
    }

    @Test
    fun whenEveryModelIsAtItsLimit_theErrorSaysWhenToTryAgain() = runTest {
        (searching + searching.map { "$it without search" }).forEach { errors[it] = AppError.AIError.RateLimited(120_000) }
        assertEquals("Every AI model is at its limit right now. Try again in about 2 minutes.", errorOf().message)
    }

    @Test
    fun otherModelsAreNotAsked_whenTheyCannotHelp() = runTest {
        for (error in listOf(AppError.NetworkError.NoConnection(), AppError.AIError.Blocked())) {
            errors["gemini-4-hydrogen"] = error
            assertEquals(error, errorOf())
            assertEquals(listOf("gemini-4-hydrogen"), asked)
        }
        errors["gemini-4-hydrogen"] = AppError.NetworkError.Timeout()
        textBeforeError = "Half an ans"
        errorOf()
        assertEquals("Text on the screen isn't swapped", listOf("gemini-4-hydrogen"), asked)
    }

    @Test
    fun textRequests_switchTooAndNeverUseGrok() = runTest {
        errors["gemini-3.5-flash-lite without search"] = AppError.AIError.ProviderUnavailable("x")
        val result = switcher.generateContent(AIRequest("Sort this", tier = ModelTier.CLASSIFICATION_EXTRACTION))
        assertEquals("gemini-3.8-flash without search", (result as Result.Success).data)
    }

    @Test
    fun googlesLimitMessages_areUnderstood() {
        assertEquals(
            AppError.AIError.RateLimited(23_500),
            limitFrom("You exceeded your current quota. Please retry in 23.5s.")
        )
        assertEquals(
            AppError.AIError.QuotaExceeded(),
            limitFrom("Quota exceeded for quotaId: GenerateRequestsPerDayPerProjectPerModel-FreeTier. Please retry in 3s.")
        )
        assertEquals(AppError.AIError.RateLimited(), limitFrom("Resource has been exhausted"))
        assertNull(limitFrom("The model is overloaded."))
    }
}
