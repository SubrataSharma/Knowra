package com.knowra.feature.chat.presentation

import com.knowra.core.common.model.spokenList

/** What Knowra says when it carries out a spoken command. */
internal object SpokenReplies {
    const val NOTHING_TO_SAVE = "There's no answer to save yet."
    const val ALREADY_SAVED = "That's already in your library."
    const val SAVED = "Saved to your library."
    const val NOTHING_TO_REPEAT = "There's no answer to repeat yet."
    const val NOTHING_SAVED = "You haven't saved any answers yet. After an answer, say: save this."
    const val SAVED_ANSWER_GONE = "That answer isn't in your library anymore."
    const val NEW_CHAT = "Okay, new chat. What would you like to know?"
    const val NO_CHATS = "You don't have any chats yet."
    const val NO_TOPICS =
        "You aren't following any topics yet. Say follow, and then a topic. For example: follow quantum computing."
    const val WHICH_TOPIC_TO_FOLLOW = "Which topic? Say follow, and then its name."
    const val WHICH_TOPIC_TO_UNFOLLOW = "Which topic? Say unfollow, and then its name."
    const val WHAT_TO_NOTE = "What should I note? Say: take a note, and then your note."
    const val NO_NOTES = "You don't have any notes yet. Say: take a note, and then your note."
    const val NO_SUCH_NOTE = "I couldn't find a note about that."
    const val CONFIRM_CLEARING_CHATS =
        "This deletes all your chats from this phone and your account. Saved answers, notes and topics stay. Say yes to delete them."
    const val CHATS_CLEARED = "All your chats were deleted."
    const val NOTHING_DELETED = "Okay, nothing was deleted."

    private const val HOW_TO_HEAR_IT = "To hear the newest one, say: read my saved answer."

    fun savedAnswers(titles: List<String>): String =
        if (titles.size == 1) "You have one saved answer: ${sentence(titles.first())} $HOW_TO_HEAR_IT"
        else "You have ${titles.size} saved answers. The newest are: " +
            titles.take(3).joinToString(" ", transform = ::sentence) + " $HOW_TO_HEAR_IT"

    fun lastChat(title: String) = "Here's your last chat: ${sentence(title)} What would you like to know?"
    fun topics(names: List<String>) = "You follow ${spokenList(names)}."
    fun following(topic: String) = "You're now following $topic. It will be in your daily briefing."
    fun unfollowed(topic: String) = "You're no longer following $topic."
    fun wasNotFollowing(topic: String) = "You weren't following $topic."

    fun noted(note: String) = "Noted: ${sentence(note)}"
    fun noteDeleted(note: String) = "I deleted this note: ${sentence(note)}"
    fun severalNotesMatch(count: Int) = "$count of your notes match. Say more of the one you mean."

    fun notes(notes: List<String>): String {
        val count = if (notes.size == 1) "You have one note." else "You have ${notes.size} notes."
        val rest = if (notes.size > MAX_NOTES) " The others are in your library." else ""
        return "$count ${notes.take(MAX_NOTES).joinToString(" ", transform = ::sentence)}$rest"
    }

    fun knownAbout(subject: String, notes: List<String>, answers: List<Pair<String, String>>): String {
        if (notes.isEmpty() && answers.isEmpty()) return "You have no notes or saved answers about $subject."
        val fromNotes = notes.take(MAX_NOTES).map { "You noted: ${sentence(it)}" }
        val fromAnswers = answers.take(2).map { (title, answer) -> "You saved this about ${sentence(title)} $answer" }
        return (fromNotes + fromAnswers).joinToString("\n")
    }

    private const val MAX_NOTES = 5

    private fun sentence(text: String) = text.trim().trimEnd('.', '?', '!', ' ') + "."
}
