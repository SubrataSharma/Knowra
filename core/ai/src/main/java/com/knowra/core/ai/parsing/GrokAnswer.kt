package com.knowra.core.ai.parsing

import com.knowra.core.ai.contract.GroundedClaim
import com.knowra.core.ai.contract.SearchGrounding
import com.knowra.core.ai.contract.WebSource
import java.net.URI

/**
 * Grok's search puts its sources into the text, such as "It is faster.[[1]](https://example.com)". This takes
 * them out again. Only pages that the search itself reported count as sources.
 */
class GrokAnswer(rawText: String, foundUrls: List<String>) {
    val text: String
    val grounding: SearchGrounding

    init {
        val found = foundUrls.filter { it.startsWith("https://") || it.startsWith("http://") }.distinct()
        val clean = StringBuilder()
        val sourcesByPassage = linkedMapOf<String, MutableSet<WebSource>>()
        var position = 0
        for (mark in MARK.findAll(rawText)) {
            clean.append(rawText, position, mark.range.first)
            position = mark.range.last + 1
            val passage = lastSentence(clean)
            val url = mark.groupValues[1]
            if (passage.isNotEmpty() && url in found) sourcesByPassage.getOrPut(passage) { linkedSetOf() } += source(url)
        }
        clean.append(rawText, position, rawText.length)
        text = clean.toString()
        grounding = SearchGrounding(
            claims = sourcesByPassage.map { (passage, sources) -> GroundedClaim(passage, sources.toList()) },
            sources = found.map(::source)
        )
    }

    private fun source(url: String) =
        WebSource(title = runCatching { URI(url).host }.getOrNull()?.removePrefix("www.") ?: "Web page", url = url)

    private fun lastSentence(text: CharSequence): String {
        val line = text.toString().trimEnd().substringAfterLast('\n').replace(LIST_SIGN, "")
        val start = SENTENCE_END.findAll(line).lastOrNull { it.range.last < line.length - 1 }?.range?.last?.plus(1) ?: 0
        return line.substring(start).trim()
    }

    private companion object {
        val MARK = Regex("""\s?\[\[\d+]]\((https?://\S+?)\)(?=[\s\[.,;:!?।*]|$)""")
        val SENTENCE_END = Regex("""[.!?।]\s+""")
        val LIST_SIGN = Regex("""^\s*(?:[-*•]|\d+\.)\s+""")
    }
}
