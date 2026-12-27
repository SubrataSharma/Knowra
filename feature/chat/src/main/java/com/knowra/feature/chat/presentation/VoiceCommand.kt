package com.knowra.feature.chat.presentation

/** Things that can be said to Knowra instead of a question. They run on the phone, without Gemini. */
internal sealed interface VoiceCommand {
    data object SaveAnswer : VoiceCommand
    data object RepeatAnswer : VoiceCommand
    data object PlayBriefing : VoiceCommand
    data object ListTopics : VoiceCommand
    data object ListSavedAnswers : VoiceCommand
    data object ReadSavedAnswer : VoiceCommand
    data object ContinueLastChat : VoiceCommand
    data object ListNotes : VoiceCommand
    data object DeleteLastNote : VoiceCommand
    data object ClearChats : VoiceCommand
    data object NewChat : VoiceCommand
    data object End : VoiceCommand

    /** [topic] is null if it wasn't named, as in "follow this". */
    data class Follow(val topic: String?) : VoiceCommand
    data class Unfollow(val topic: String?) : VoiceCommand

    /** [text] is null if nothing was said after "take a note". */
    data class AddNote(val text: String?) : VoiceCommand
    data class DeleteNote(val about: String) : VoiceCommand

    /** Searches the notes and saved answers on the phone. */
    data class FindInLibrary(val subject: String) : VoiceCommand
}

private val POLITE_START = Regex("""^(?:(?:hey|hi|ok|okay),? )?(?:knowra,? |nora,? )?(?:please )?(?:(?:can|could|would) you )?(?:please )?""", RegexOption.IGNORE_CASE)
private val POLITE_END = Regex("""(?: please| for me| thanks| thank you| knowra)+$""", RegexOption.IGNORE_CASE)

private fun phrase(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)

private val SAVE = phrase("""(?:save|bookmark|keep)(?: (?:this|that|it|the|your|last|answer))+(?: (?:in|to)(?: my| the)? library)?""")
private val REPEAT = phrase("""repeat(?: (?:this|that|it|the answer|the last answer))?(?: again)?|say (?:that|it) again""")
private val BRIEFING = phrase("""(?:(?:give me|read me|tell me|play me|read|play|start|what's|what is) )?(?:(?:my|the|today's|a) )*(?:(?:daily|morning) )?briefing(?: (?:for )?today)?""")
private val TOPICS = phrase("""(?:what|which)(?: topics| subjects)?(?: am i| do i) follow(?:ing)?|(?:read|list|show)(?: me)? my topics|what are my topics""")
private val SAVED = phrase("""what (?:have i|did i|do i have) saved?|(?:read|list|show)(?: me)? my (?:saved )?(?:answers|library)|what's in my library""")
private val READ_SAVED = phrase("""(?:read|play)(?: me)? my (?:last |latest |newest )?saved answer""")
private val LAST_CHAT = phrase("""(?:open|continue|go back to|resume) (?:my |the )?(?:last|previous|latest) (?:chat|conversation)""")
private val NEW_CHAT = phrase("""(?:start )?(?:a )?new (?:chat|conversation)|start over""")
private val END = phrase("""(?:ok |okay )?(?:stop|stop listening|goodbye|good bye|bye|bye bye|that's all|that is all|i'm done|never mind|forget it|forget that|end(?: the| this)? (?:chat|conversation))""")
private val UNFOLLOW = phrase("""(?:unfollow|stop following)(?: the)?(?: topic| subject)? (.+)""")
private val FOLLOW = phrase("""(?:start following|follow)(?: the)?(?: topic| subject)?(?: of)? (.+)""")
private val ADD_NOTE = phrase("""(?:(?:take|make|add|write)(?: down)? a note|note(?: down)? that|note down|remember)(?:[:,]? (?:that |of )?(.+))?""")
private val HOW_TO_ANSWER = phrase("""from now on,? .+""")
private val LIST_NOTES = phrase("""(?:read|list|show)(?: me)? my notes|what are my notes|what have i noted|what do you (?:know|remember) about me""")
private val DELETE_LAST_NOTE = phrase("""(?:delete|remove) (?:my |the )?last note""")
private val DELETE_NOTE = phrase("""(?:forget|(?:delete|remove) (?:my |the )?note)(?: that| about)+ (.+)""")
private val FIND = phrase("""(?:what do i (?:already )?know|what have i (?:saved|noted)|what do my notes say) (?:about|on) (.+)|search my (?:library|notes|saved answers) for (.+)""")
private val CLEAR_CHATS = phrase("""(?:delete|clear)(?: all)?(?: of)?(?: my| the)? (?:chats|conversations|history|chat history)""")
private val YES = phrase("""(?:yes|yeah|yep|sure|confirm)(?: (?:please|delete (?:them|it|all)))*|delete them""")
private val NO = phrase("""(?:no|nope|cancel|don't)(?: .*)?""")
private val UNNAMED = phrase("""(?:this|that|it|the)(?: (?:topic|subject|one))?|topic|subject""")

/** "Follow the evidence that..." is a question, so longer phrases aren't taken as a topic. */
private const val MAX_TOPIC_WORDS = 6

/** Returns null for a question. Only whole phrases count, so a question that mentions saving isn't a command. */
internal fun parseVoiceCommand(heard: String): VoiceCommand? {
    val exact = tidy(heard).replace(POLITE_START, "")
    val text = exact.replace(", ", " ").replace(POLITE_END, "").trim()
    return when {
        LIST_NOTES.matches(text) -> VoiceCommand.ListNotes
        DELETE_LAST_NOTE.matches(text) -> VoiceCommand.DeleteLastNote
        CLEAR_CHATS.matches(text) -> VoiceCommand.ClearChats
        // A note keeps its commas.
        HOW_TO_ANSWER.matches(exact) -> VoiceCommand.AddNote(exact.replaceFirstChar(Char::uppercase))
        ADD_NOTE.matches(exact) ->
            VoiceCommand.AddNote(ADD_NOTE.matchEntire(exact)!!.groupValues[1].trim().ifEmpty { null }?.replaceFirstChar(Char::uppercase))
        SAVE.matches(text) -> VoiceCommand.SaveAnswer
        REPEAT.matches(text) -> VoiceCommand.RepeatAnswer
        BRIEFING.matches(text) -> VoiceCommand.PlayBriefing
        TOPICS.matches(text) -> VoiceCommand.ListTopics
        SAVED.matches(text) -> VoiceCommand.ListSavedAnswers
        READ_SAVED.matches(text) -> VoiceCommand.ReadSavedAnswer
        LAST_CHAT.matches(text) -> VoiceCommand.ContinueLastChat
        NEW_CHAT.matches(text) -> VoiceCommand.NewChat
        END.matches(text) -> VoiceCommand.End
        FIND.matches(text) -> VoiceCommand.FindInLibrary(FIND.matchEntire(text)!!.groupValues.drop(1).first { it.isNotEmpty() })
        DELETE_NOTE.matches(text) -> VoiceCommand.DeleteNote(DELETE_NOTE.matchEntire(text)!!.groupValues[1])
        else -> topicIn(UNFOLLOW, text) { VoiceCommand.Unfollow(it) } ?: topicIn(FOLLOW, text) { VoiceCommand.Follow(it) }
    }
}

/** The reply to a yes-or-no question, or null if it was something else. */
internal fun parseYesOrNo(heard: String): Boolean? {
    val text = tidy(heard).replace(", ", " ")
    return when {
        YES.matches(text) -> true
        NO.matches(text) -> false
        else -> null
    }
}

private fun tidy(heard: String): String = heard.replace('’', '\'').trim().trimEnd('.', '!', '?', ',', ' ')

private fun topicIn(pattern: Regex, text: String, command: (String?) -> VoiceCommand): VoiceCommand? {
    val topic = pattern.matchEntire(text)?.groupValues?.get(1)?.trim() ?: return null
    return when {
        UNNAMED.matches(topic) -> command(null)
        topic.startsWith("up", ignoreCase = true) && topic.getOrNull(2)?.isLetter() != true -> null
        topic.split(' ').size > MAX_TOPIC_WORDS -> null
        else -> command(topic)
    }
}
