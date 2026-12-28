package com.knowra.core.ai.parsing

import com.knowra.core.ai.contract.ResearchCitation

private const val SEPARATOR = "||"
private const val SEARCH_SOURCES = "search:"

/** Reads a list that was saved with [SEPARATOR] between its items. */
fun String?.toSavedList(): List<String> = this?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty()

/** Saves the names of the sources, in order. The prefix tells them from the lists the model used to write itself. */
fun encodeSourceNames(citations: List<ResearchCitation>): String =
    SEARCH_SOURCES + citations.joinToString(SEPARATOR) { it.title.replace(SEPARATOR, " ") }

/** Null if the sources didn't come from Google Search. */
fun decodeSourceNames(saved: String?): List<ResearchCitation>? {
    if (saved == null || !saved.startsWith(SEARCH_SOURCES)) return null
    return saved.removePrefix(SEARCH_SOURCES).toSavedList().mapIndexed { i, name ->
        ResearchCitation(index = i + 1, sourceId = "web-${i + 1}", title = name, publisher = name)
    }
}
