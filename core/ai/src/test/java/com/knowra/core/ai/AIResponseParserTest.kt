package com.knowra.core.ai

import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.parsing.AIResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AIResponseParserTest {

    @Test
    fun parse_withoutSourcesOrEvidence_returnsInsufficientEvidence() {
        val markdown = """
            ## Direct Answer
            Test-time compute scaling systematically improves reasoning accuracy.
            
            ## Detailed Explanation
            By generating multiple candidate paths and applying search, models prune invalid paths.
            
            ### Key Findings
            - Finding 1: Reduces hallucination rates significantly.
            - Finding 2: Scales logarithmically with problem complexity.
            
            ### Suggested Follow-up
            - What is the energy trade-off?
        """.trimIndent()

        val response = AIResponseParser.parse(markdown)

        assertEquals("Test-time compute scaling systematically improves reasoning accuracy.", response.directAnswer)
        assertTrue(response.detailedExplanation.contains("candidate paths"))
        assertEquals(2, response.keyFindings.size)
        assertEquals(1, response.suggestedFollowUps.size)
        assertEquals(EvidenceStatus.INSUFFICIENT_EVIDENCE, response.evidenceStatus)
    }

    @Test
    fun parse_withCitationsOnly_isPartiallySupported() {
        val markdown = """
            ## Direct Answer
            Linear attention achieves sub-quadratic complexity.
            
            ### Sources
            [1]: State Space Duality — ArXiv 2024
        """.trimIndent()

        val response = AIResponseParser.parse(markdown)
        assertEquals(1, response.citations.size)
        assertEquals(EvidenceStatus.PARTIALLY_SUPPORTED, response.evidenceStatus)
    }

    @Test
    fun parse_withCitationsAndEvidence_isSupported() {
        val markdown = """
            ## Direct Answer
            Empirical scaling laws hold across mathematical domains.
            
            ### Sources
            [1]: Stanford AI Lab — MATH Scaling Benchmark 2024
            
            ### Supporting Evidence
            - Peer-reviewed benchmark results show 15% gain on Olympiad problems.
        """.trimIndent()

        val response = AIResponseParser.parse(markdown)
        assertEquals(1, response.citations.size)
        assertEquals(1, response.supportingEvidence.size)
        assertEquals(EvidenceStatus.SUPPORTED, response.evidenceStatus)
    }

    @Test
    fun parse_withConflictingEvidence_isConflicting() {
        val markdown = """
            ## Direct Answer
            Transformers versus Recurrent SSM trade-offs.
            
            ### Sources
            [1]: Benchmark Paper — 2024
            
            ### Conflicting Evidence
            - Study A found SSMs drop associative recall on multi-needle retrieval tests.
        """.trimIndent()

        val response = AIResponseParser.parse(markdown)
        assertEquals(1, response.citations.size)
        assertEquals(1, response.conflictingEvidence.size)
        assertEquals(EvidenceStatus.CONFLICTING, response.evidenceStatus)
    }

    @Test
    fun parse_emptyString_returnsUnverified() {
        val response = AIResponseParser.parse("")
        assertEquals("", response.directAnswer)
        assertEquals(EvidenceStatus.UNVERIFIED, response.evidenceStatus)
    }
}
