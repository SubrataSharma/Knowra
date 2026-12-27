package com.knowra.feature.chat.presentation

/** What Ask Knowra does as soon as it opens from another screen. */
sealed interface AskStart {
    /** Listens straight away. */
    data object Listen : AskStart

    /** Asks a question and reads the answer aloud. */
    data class Ask(val question: String) : AskStart

    data object PlayBriefing : AskStart

    /** Reads a saved answer aloud. Follow-up questions continue its chat. */
    data class ReadSaved(val answerId: String) : AskStart

    data class OpenChat(val conversationId: String) : AskStart
}
