package com.knowra.core.firebase.ailogic

import com.google.firebase.ai.type.GroundingMetadata
import com.knowra.core.ai.contract.GroundedClaim
import com.knowra.core.ai.contract.SearchGrounding
import com.knowra.core.ai.contract.WebSource

/**
 * Joins what Google Search found over a streamed answer. The findings can come in several parts, and each
 * part numbers its own sources, so the numbers are replaced with the pages straight away.
 */
internal class GroundingCollector {
    private val claims = linkedSetOf<GroundedClaim>()
    private val sources = linkedSetOf<WebSource>()
    private var suggestionsHtml: String? = null
    private var hasSearched = false

    fun add(metadata: GroundingMetadata) {
        val pages = metadata.groundingChunks.map { chunk ->
            val url = chunk.web?.uri?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
            url?.let { WebSource(title = chunk.web?.title ?: chunk.web?.domain ?: "Web page", url = it) }
        }
        val suggestions = metadata.searchEntryPoint?.renderedContent?.takeIf { it.isNotBlank() }
        hasSearched = hasSearched || pages.isNotEmpty() || suggestions != null || metadata.webSearchQueries.isNotEmpty()
        sources += pages.filterNotNull()
        suggestionsHtml = suggestions ?: suggestionsHtml
        metadata.groundingSupports.forEach { support ->
            // Google sometimes points to sources it didn't send.
            val supporting = support.groundingChunkIndices.mapNotNull(pages::getOrNull)
            if (supporting.isNotEmpty()) claims += GroundedClaim(support.segment.text, supporting)
        }
    }

    fun result(): SearchGrounding? =
        if (hasSearched) SearchGrounding(claims.toList(), sources.toList(), suggestionsHtml) else null
}
