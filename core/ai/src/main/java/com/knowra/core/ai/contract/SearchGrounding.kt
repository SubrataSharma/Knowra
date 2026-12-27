package com.knowra.core.ai.contract

/** A web page that Google Search returned. */
data class WebSource(val title: String, val url: String)

/** A passage of the answer, and the pages that Google says support it. */
data class GroundedClaim(val text: String, val sources: List<WebSource>)

data class SearchGrounding(
    val claims: List<GroundedClaim> = emptyList(),
    val sources: List<WebSource> = emptyList(),
    /** Google requires these suggestions to be shown, unchanged, with every answer that used Search. */
    val searchSuggestionsHtml: String? = null
)
