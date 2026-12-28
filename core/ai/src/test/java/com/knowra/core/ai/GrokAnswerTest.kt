package com.knowra.core.ai

import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.parsing.GroundedAnswer
import com.knowra.core.ai.parsing.GrokAnswer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GrokAnswerTest {
    private val nature = "https://www.nature.com/a_(b)"
    private val arxiv = "https://arxiv.org/x"

    @Test
    fun sourcesMoveFromTheTextToTheAnswer() {
        val raw = "## Direct Answer\nIt is old. It is **faster**.[[1]]($nature)[[2]]($arxiv) Really.\n\n" +
            "### Key Findings\n- Uses less memory [[2]]($arxiv)\n- Invented [[3]](https://made-up.com)"
        val grok = GrokAnswer(raw, listOf(nature, arxiv))
        assertFalse(grok.text.contains("http"))
        assertEquals(listOf("It is **faster**.", "Uses less memory"), grok.grounding.claims.map { it.text })

        val answer = GroundedAnswer.build(grok.text, grok.grounding)
        assertEquals("It is old. It is **faster**. [1, 2] Really.", answer.directAnswer)
        assertEquals(listOf("Uses less memory [2]", "Invented"), answer.keyFindings)
        assertEquals(listOf("nature.com", "arxiv.org"), answer.citations.map { it.title })
        assertEquals(EvidenceStatus.SUPPORTED, answer.evidenceStatus)
    }

    @Test
    fun withoutSources_nothingIsSupported() {
        val grok = GrokAnswer("## Direct Answer\nYes.", emptyList())
        assertEquals(EvidenceStatus.INSUFFICIENT_EVIDENCE, GroundedAnswer.build(grok.text, grok.grounding).evidenceStatus)
    }
}
