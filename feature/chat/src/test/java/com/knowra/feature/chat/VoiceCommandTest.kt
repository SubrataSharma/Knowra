package com.knowra.feature.chat

import com.knowra.core.common.model.VoiceLanguage
import com.knowra.feature.chat.presentation.VoiceCommand
import com.knowra.feature.chat.presentation.normalize
import com.knowra.feature.chat.presentation.parseVoiceCommand
import com.knowra.feature.chat.presentation.parseYesOrNo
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

    @Test
    fun bengaliAndHindiCommands_areUnderstood() {
        mapOf(
            "এটা সেভ করো" to VoiceCommand.SaveAnswer,
            "আবার বলো।" to VoiceCommand.RepeatAnswer,
            "আজকের ব্রিফিং শোনাও" to VoiceCommand.PlayBriefing,
            "আমি কী কী ফলো করি?" to VoiceCommand.ListTopics,
            "জিন এডিটিং ফলো করা বন্ধ করো" to VoiceCommand.Unfollow("জিন এডিটিং"),
            "নোট করো আমি একজন নার্স" to VoiceCommand.AddNote("আমি একজন নার্স"),
            "এখন থেকে সহজ ভাষায় বলো" to VoiceCommand.AddNote("এখন থেকে সহজ ভাষায় বলো"),
            "ব্যাটারি সম্পর্কে আমি কী জানি?" to VoiceCommand.FindInLibrary("ব্যাটারি"),
            "একটু আস্তে বলো" to VoiceCommand.ChangeSpeed(faster = false),
            "ইংরেজিতে বলো" to VoiceCommand.ChangeLanguage(VoiceLanguage.ENGLISH),
            "প্রতিদিন সকালে ব্রিফিংয়ের কথা মনে করিয়ে দাও" to VoiceCommand.SetBriefingReminder(true),
            "ধন্যবাদ" to VoiceCommand.End,
            "इसे सेव कर लो" to VoiceCommand.SaveAnswer,
            "फिर से बोलो" to VoiceCommand.RepeatAnswer,
            "मेरी ब्रीफ़िंग सुनाओ" to VoiceCommand.PlayBriefing,
            "मैं क्या क्या फॉलो करता हूँ" to VoiceCommand.ListTopics,
            "क्वांटम कंप्यूटिंग को फॉलो करो" to VoiceCommand.Follow("क्वांटम कंप्यूटिंग"),
            "जीन एडिटिंग अनफ़ॉलो करो" to VoiceCommand.Unfollow("जीन एडिटिंग"),
            "याद रखो कि मैं नर्स हूँ" to VoiceCommand.AddNote("मैं नर्स हूँ"),
            "बैटरी के बारे में मैं क्या जानता हूँ?" to VoiceCommand.FindInLibrary("बैटरी"),
            "थोड़ा तेज़ बोलो" to VoiceCommand.ChangeSpeed(faster = true),
            "बांग्ला में बात करो" to VoiceCommand.ChangeLanguage(VoiceLanguage.BENGALI),
            "धन्यवाद" to VoiceCommand.End
        ).forEach { (words, command) -> assertEquals(words, parsed(command), parseVoiceCommand(words)) }

        listOf("কোয়ান্টাম কম্পিউটার কীভাবে কাজ করে?", "ব্যাটারি কেন গরম হয়?", "क्वांटम कंप्यूटर कैसे काम करता है?", "बैटरी गरम क्यों होती है?")
            .forEach { assertNull(it, parseVoiceCommand(it)) }
        assertEquals(true, parseYesOrNo("হ্যাঁ"))
        assertEquals(true, parseYesOrNo("हाँ, हटा दो"))
        assertEquals(false, parseYesOrNo("না"))
        assertEquals(false, parseYesOrNo("नहीं"))
    }

    /** What is heard is normalized, so the expected text has to be too. */
    private fun parsed(command: VoiceCommand): VoiceCommand = when (command) {
        is VoiceCommand.AddNote -> VoiceCommand.AddNote(command.text?.let(::normalize))
        is VoiceCommand.Follow -> VoiceCommand.Follow(command.topic?.let(::normalize))
        is VoiceCommand.Unfollow -> VoiceCommand.Unfollow(command.topic?.let(::normalize))
        is VoiceCommand.FindInLibrary -> VoiceCommand.FindInLibrary(normalize(command.subject))
        else -> command
    }
}
