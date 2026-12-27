package com.knowra.feature.chat

import com.knowra.feature.chat.presentation.cleanForSpeech
import com.knowra.feature.chat.presentation.splitForSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechTextTest {
    @Test
    fun cleanForSpeech_removesMarkdownLinksAndSourceNumbers() {
        assertEquals(
            "Answer\nSparse models are fast. See the paper.",
            cleanForSpeech("## Answer\n- **Sparse** models are fast [1, 2]. See [the paper](https://example.com).")
        )
    }

    @Test
    fun splitForSpeech_splitsAtSentencesAndKeepsEveryWord() {
        val text = "One two three. Four five six. Seven eight nine."
        val parts = splitForSpeech(text, 20)
        assertTrue(parts.all { it.length <= 20 })
        assertEquals("One two three.", parts.first())
        assertEquals(text, parts.joinToString(" "))
    }

    @Test
    fun splitForSpeech_handlesTextWithoutSpaces() {
        assertEquals(listOf("aaaa", "aaaa", "aa"), splitForSpeech("a".repeat(10), 4))
    }
}
