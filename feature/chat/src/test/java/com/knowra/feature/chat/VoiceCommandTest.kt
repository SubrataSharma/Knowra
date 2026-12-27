package com.knowra.feature.chat

import com.knowra.feature.chat.presentation.VoiceCommand
import com.knowra.feature.chat.presentation.parseVoiceCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandTest {

    @Test
    fun commands_areUnderstoodInDifferentWords() {
        mapOf(
            "Save this." to VoiceCommand.SaveAnswer,
            "hey Knowra, can you save that answer to my library please" to VoiceCommand.SaveAnswer,
            "Say that again" to VoiceCommand.RepeatAnswer,
            "Play my briefing" to VoiceCommand.PlayBriefing,
            "Give me today's briefing" to VoiceCommand.PlayBriefing,
            "What\u2019s my daily briefing?" to VoiceCommand.PlayBriefing,
            "What topics am I following?" to VoiceCommand.ListTopics,
            "What have I saved?" to VoiceCommand.ListSavedAnswers,
            "Read my latest saved answer" to VoiceCommand.ReadSavedAnswer,
            "Continue my last chat" to VoiceCommand.ContinueLastChat,
            "Take a note: the trial starts in May, not June" to VoiceCommand.AddNote("The trial starts in May, not June"),
            "Hey Knowra, remember that I'm a nurse" to VoiceCommand.AddNote("I'm a nurse"),
            "Take a note" to VoiceCommand.AddNote(null),
            "From now on, answer in simple words" to VoiceCommand.AddNote("From now on, answer in simple words"),
            "Read my notes" to VoiceCommand.ListNotes,
            "What do you know about me?" to VoiceCommand.ListNotes,
            "Delete my last note" to VoiceCommand.DeleteLastNote,
            "Forget that I'm a nurse" to VoiceCommand.DeleteNote("I'm a nurse"),
            "What do I know about batteries?" to VoiceCommand.FindInLibrary("batteries"),
            "Search my library for gene editing" to VoiceCommand.FindInLibrary("gene editing"),
            "Delete all my chats" to VoiceCommand.ClearChats,
            "Never mind" to VoiceCommand.End,
            "New chat" to VoiceCommand.NewChat,
            "Stop" to VoiceCommand.End,
            "Okay, that's all, thanks" to VoiceCommand.End,
            "Follow quantum computing" to VoiceCommand.Follow("quantum computing"),
            "Please follow the topic CRISPR" to VoiceCommand.Follow("CRISPR"),
            "Follow this topic" to VoiceCommand.Follow(null),
            "Stop following gene editing" to VoiceCommand.Unfollow("gene editing")
        ).forEach { (words, command) -> assertEquals(words, command, parseVoiceCommand(words)) }
    }

    @Test
    fun questions_areNotCommands() {
        listOf(
            "How can we save the rainforest?",
            "Save the whales, does it work?",
            "What is a briefing document?",
            "What do scientists know about dark matter?",
            "Can people remember dreams?",
            "Follow up on that",
            "Follow the evidence and tell me whether coffee is healthy",
            "Stop smoking, what happens to the lungs?",
            "What's new in quantum computing?",
            "Please explain gene editing"
        ).forEach { assertNull(it, parseVoiceCommand(it)) }
    }
}
