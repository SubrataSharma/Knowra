package com.knowra.core.common.model

import java.time.LocalDate

/**
 * The daily briefing is an ordinary conversation with a fixed id. That way it is made once a day,
 * can be heard again, and takes follow-up questions.
 */
object DailyBriefing {
    const val TITLE = "Daily briefing"

    /** Following other topics or changing the language changes the id, so the next briefing is a new one. */
    fun conversationId(
        userId: String,
        day: LocalDate,
        topicIds: Collection<String>,
        language: VoiceLanguage
    ): String {
        val topics = topicIds.sorted().joinToString("|").hashCode().toUInt().toString(16)
        return "briefing-$userId-$day-$topics-${language.code}"
    }

    fun question(topicNames: List<String>): String =
        "What's new in ${spokenList(topicNames)}? Give me the most important recent finding for each."
}

/** "A", "A and B" or "A, B and C". */
fun spokenList(items: List<String>): String =
    if (items.size < 2) items.joinToString() else "${items.dropLast(1).joinToString()} and ${items.last()}"
