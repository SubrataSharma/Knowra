package com.knowra.core.ai.parsing

import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.contract.GroundedClaim
import com.knowra.core.ai.contract.ResearchCitation
import com.knowra.core.ai.contract.ResearchResponse
import com.knowra.core.ai.contract.SearchGrounding
import com.knowra.core.ai.contract.WebSource

/**
 * Turns Gemini's text and Google Search's findings into an answer. Sources and the evidence rating come only
 * from Google Search. What the model writes about its own sources is never trusted.
 */
object GroundedAnswer {
    private val SOURCE_NUMBERS = Regex("""\s?\[\d{1,2}(?:\s*,\s*\d{1,2})*]""")
    private const val MARK_START = '\uE000'
    private const val MARK_END = '\uE001'
    private val MARK = Regex("$MARK_START([^$MARK_END]*)$MARK_END")

    fun build(rawText: String, grounding: SearchGrounding?): ResearchResponse {
        val sources = grounding?.let { it.claims.flatMap(GroundedClaim::sources) + it.sources }.orEmpty().distinct()
        val marked = markClaims(rawText, grounding?.claims.orEmpty(), sources)
        val numbered = MARK.replace(removeSourceNumbers(marked)) { " [${it.groupValues[1]}]" }
        val parsed = AIResponseParser.parse(numbered)

        return parsed.copy(
            citations = sources.mapIndexed { i, source ->
                ResearchCitation(i + 1, "web-${i + 1}", source.title, source.title, source.url)
            },
            evidenceStatus = rate(parsed, grounding, sources),
            searchSuggestionsHtml = grounding?.searchSuggestionsHtml
        )
    }

    fun removeSourceNumbers(text: String): String = SOURCE_NUMBERS.replace(text, "")

    /** "Supported" needs two different sites behind the direct answer itself. */
    private fun rate(parsed: ResearchResponse, grounding: SearchGrounding?, sources: List<WebSource>): EvidenceStatus {
        val directAnswerSites = SOURCE_NUMBERS.findAll(parsed.directAnswer)
            .flatMap { Regex("""\d+""").findAll(it.value) }
            .mapNotNull { sources.getOrNull(it.value.toInt() - 1)?.title }
            .toSet()
        return when {
            grounding == null -> EvidenceStatus.UNVERIFIED
            grounding.claims.none { it.sources.isNotEmpty() } -> EvidenceStatus.INSUFFICIENT_EVIDENCE
            parsed.conflictingEvidence.isNotEmpty() -> EvidenceStatus.CONFLICTING
            directAnswerSites.size >= 2 -> EvidenceStatus.SUPPORTED
            else -> EvidenceStatus.PARTIALLY_SUPPORTED
        }
    }

    /**
     * Marks the end of every supported passage. Passages are found by their text, because Google's positions
     * count bytes. The marks are private characters, so they can't be mixed up with numbers the model wrote.
     */
    private fun markClaims(text: String, claims: List<GroundedClaim>, sources: List<WebSource>): String {
        val numbersByEnd = sortedMapOf<Int, MutableSet<Int>>()
        var searchFrom = 0
        for (claim in claims) {
            val passage = claim.text.trim()
            if (passage.isEmpty() || claim.sources.isEmpty()) continue
            val start = text.indexOf(passage, searchFrom).takeIf { it >= 0 } ?: text.indexOf(passage)
            if (start < 0) continue
            searchFrom = start
            numbersByEnd.getOrPut(start + passage.length) { sortedSetOf() } += claim.sources.map { sources.indexOf(it) + 1 }
        }
        val result = StringBuilder(text)
        numbersByEnd.entries.reversed().forEach { (end, numbers) ->
            result.insert(end, "$MARK_START${numbers.joinToString(", ")}$MARK_END")
        }
        return result.toString()
    }
}
