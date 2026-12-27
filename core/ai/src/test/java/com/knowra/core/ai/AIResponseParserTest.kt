package com.knowra.core.ai

import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.parsing.AIResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AIResponseParserTest {

    @Test
    fun parse_readsEverySection() {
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
        assertEquals(EvidenceStatus.UNVERIFIED, response.evidenceStatus)
    }

    @Test
    fun parse_neverRatesAnAnswerFromItsOwnText() {
        val response = AIResponseParser.parse(
            """
            ## Direct Answer
            Scaling laws hold.

            ### Sources
            [1]: Stanford AI Lab — MATH Scaling Benchmark 2024

            ### Supporting Evidence
            - Benchmark results show a 15% gain.
            """.trimIndent()
        )
        assertEquals(EvidenceStatus.UNVERIFIED, response.evidenceStatus)
    }

    @Test
    fun parse_keepsBoldTextAtTheStartOfABullet() {
        val response = AIResponseParser.parse("## Key Findings\n- **Speed**: faster\n* **Cost**: lower")
        assertEquals(listOf("**Speed**: faster", "**Cost**: lower"), response.keyFindings)
    }

    @Test
    fun parse_emptyString_returnsUnverified() {
        val response = AIResponseParser.parse("")
        assertEquals("", response.directAnswer)
        assertEquals(EvidenceStatus.UNVERIFIED, response.evidenceStatus)
    }
}
