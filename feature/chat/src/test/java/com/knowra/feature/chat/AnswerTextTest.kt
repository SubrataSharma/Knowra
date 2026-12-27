package com.knowra.feature.chat

import com.knowra.core.designsystem.components.answerText
import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerTextTest {
    @Test
    fun answerText_showsBoldHeadingsAndListsWithoutSigns() {
        val shown = answerText("## Direct Answer\nIt needs **less work** [1].\n- one\n- two * three")
        assertEquals("Direct Answer\nIt needs less work [1].\n• one\n• two * three", shown.text)
        assertEquals(listOf("Direct Answer", "less work"), shown.spanStyles.map { shown.text.substring(it.start, it.end) })
    }
}
