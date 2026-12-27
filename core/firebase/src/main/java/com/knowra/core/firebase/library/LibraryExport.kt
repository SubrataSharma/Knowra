package com.knowra.core.firebase.library

import com.knowra.core.ai.parsing.decodeSourceNames
import com.knowra.core.database.entity.ChatMessageEntity
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.database.entity.FollowedTopicEntity
import com.knowra.core.database.entity.SavedResearchEntity
import com.knowra.core.database.entity.UserNoteEntity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal fun libraryAsText(
    notes: List<UserNoteEntity>,
    topics: List<FollowedTopicEntity>,
    savedAnswers: List<SavedResearchEntity>,
    chats: List<Pair<ConversationEntity, List<ChatMessageEntity>>>
): String = buildString {
    appendLine("MY KNOWRA LIBRARY")

    appendLine("\n\nMY NOTES (${notes.size})\n")
    notes.forEach { appendLine("- ${it.content} (${date(it.createdAt)})") }

    appendLine("\n\nTOPICS I FOLLOW (${topics.size})\n")
    topics.forEach { appendLine("- ${it.topicName}") }

    appendLine("\n\nSAVED ANSWERS (${savedAnswers.size})")
    savedAnswers.forEach { saved ->
        appendLine("\n${saved.title}\nSaved ${date(saved.savedAt)}")
        appendAnswer(saved.directAnswer ?: saved.summary, saved.detailedExplanation, saved.citationsJson)
    }

    appendLine("\n\nCHATS (${chats.size})")
    chats.forEach { (chat, messages) ->
        appendLine("\n${chat.title}\n${date(chat.updatedAt)}")
        messages.forEach { message ->
            if (message.role == "USER") {
                appendLine("\nYou: ${message.content}")
            } else {
                append("\nKnowra: ")
                appendAnswer(message.directAnswer ?: message.content, message.detailedExplanation, message.citationsJson)
                message.keyFindingsJson?.split("||")?.filter { it.isNotBlank() }?.forEach { appendLine("- $it") }
            }
        }
    }
}

private fun StringBuilder.appendAnswer(answer: String, details: String?, sources: String?) {
    appendLine(answer)
    if (!details.isNullOrBlank()) appendLine(details)
    val names = decodeSourceNames(sources).orEmpty()
    if (names.isNotEmpty()) appendLine("Sources: " + names.joinToString { "[${it.index}] ${it.title}" })
}

private fun date(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ISO_LOCAL_DATE)
