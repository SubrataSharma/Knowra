package com.knowra.core.firebase.library

import java.util.Locale

/** Finds things by their words, on the phone. Nothing is sent anywhere. */
internal object LibrarySearch {
    private val NOT_A_WORD_CHARACTER = Regex("""[^\p{L}\p{M}\p{N}+#]+""")

    /** Words that say nothing about the subject. */
    private val COMMON_WORDS = setOf(
        "a", "about", "an", "and", "are", "as", "at", "be", "by", "can", "do", "does", "for", "from", "give", "has",
        "have", "how", "i", "in", "is", "it", "its", "me", "my", "new", "of", "on", "or", "s", "tell", "that", "the",
        "their", "there", "they", "this", "to", "was", "what", "when", "where", "which", "who", "why", "will", "with",
        "you", "your"
    )

    /** The items that contain most words of [query], best first. */
    fun <T> find(query: String, items: List<T>, text: (T) -> String): List<T> {
        val words = subjectWords(query)
        val needed = words.size - words.size / 3
        return items.map { it to matches(words, text(it)) }
            .filter { (_, matches) -> matches > 0 && matches >= needed }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    /** All items, with those that have the most in common with [query] first. */
    fun <T> rank(query: String, items: List<T>, text: (T) -> String): List<T> {
        val words = subjectWords(query)
        return items.sortedByDescending { matches(words, text(it)) }
    }

    private fun matches(words: Set<String>, text: String): Int {
        val textWords = split(text)
        // The start is enough, so that "battery" and "batteries" or a Bengali word with an ending are found too.
        return words.count { word -> val start = stem(word); textWords.any { it.startsWith(start) } }
    }

    private fun stem(word: String): String = when {
        word.length > 5 && word.endsWith("ies") -> word.dropLast(3)
        word.length > 5 && word.endsWith("y") -> word.dropLast(1)
        word.length > 3 && word.endsWith("s") -> word.dropLast(1)
        else -> word
    }

    private fun subjectWords(text: String): Set<String> = (split(text) - COMMON_WORDS).toSet()

    private fun split(text: String): List<String> =
        text.lowercase(Locale.ROOT).split(NOT_A_WORD_CHARACTER).filter { it.isNotEmpty() }
}
