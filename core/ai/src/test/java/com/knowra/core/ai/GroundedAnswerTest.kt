package com.knowra.core.ai

import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.contract.GroundedClaim
import com.knowra.core.ai.contract.SearchGrounding
import com.knowra.core.ai.contract.WebSource
import com.knowra.core.ai.parsing.GroundedAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroundedAnswerTest {
    private val nature = WebSource("nature.com", "https://example.com/1")
    private val arxiv = WebSource("arxiv.org", "https://example.com/2")
    private val answer = "## Direct Answer\nThe café effect is real. It is small.\n\n## Detailed Explanation\nIt was measured twice."

    private fun build(vararg claims: GroundedClaim) = GroundedAnswer.build(answer, SearchGrounding(claims.toList()))

    @Test
    fun sourcesTheModelWroteItself_areIgnored() {
        val text = "## Direct Answer\nIt works [1].\n\n### Sources\n[1]: Made-up Paper — Journal (2024)\n\n### Supporting Evidence\n- A made-up benchmark."
        val response = GroundedAnswer.build(text, grounding = null)
        assertEquals("It works.", response.directAnswer)
        assertTrue(response.citations.isEmpty())
        assertEquals(EvidenceStatus.UNVERIFIED, response.evidenceStatus)
    }

    @Test
    fun supportedPassages_getTheNumberOfTheirSource() {
        val response = build(
            GroundedClaim("The café effect is real.", listOf(nature)),
            GroundedClaim("It was measured twice.", listOf(arxiv, nature))
        )
        assertEquals("The café effect is real. [1] It is small.", response.directAnswer)
        assertEquals("It was measured twice. [1, 2]", response.detailedExplanation)
        assertEquals(listOf(nature.url, arxiv.url), response.citations.map { it.url })
    }

    @Test
    fun twoSitesBehindTheDirectAnswer_isSupported() {
        assertEquals(EvidenceStatus.SUPPORTED, build(GroundedClaim("The café effect is real.", listOf(nature, arxiv))).evidenceStatus)
    }

    @Test
    fun oneSite_orOnlyTheDetails_isPartlySupported() {
        val samePlace = nature.copy(url = "https://example.com/3")
        assertEquals(EvidenceStatus.PARTIALLY_SUPPORTED, build(GroundedClaim("It is small.", listOf(nature, samePlace))).evidenceStatus)
        assertEquals(EvidenceStatus.PARTIALLY_SUPPORTED, build(GroundedClaim("It was measured twice.", listOf(nature, arxiv))).evidenceStatus)
    }

    @Test
    fun searchingWithoutFindingSupport_isInsufficient() {
        assertEquals(EvidenceStatus.INSUFFICIENT_EVIDENCE, build().evidenceStatus)
    }

    @Test
    fun disagreeingSources_areConflicting() {
        val text = "$answer\n\n### Conflicting Evidence\n- One study found nothing."
        val grounding = SearchGrounding(listOf(GroundedClaim("One study found nothing.", listOf(nature))))
        assertEquals(EvidenceStatus.CONFLICTING, GroundedAnswer.build(text, grounding).evidenceStatus)
    }
}
