package com.knowra.feature.chat

import com.knowra.feature.chat.presentation.greeting
import org.junit.Assert.assertEquals
import org.junit.Test

class GreetingTest {

    @Test
    fun greeting_followsTheTimeOfDay() {
        assertEquals("Good evening", greeting(4, null))
        assertEquals("Good morning", greeting(5, null))
        assertEquals("Good afternoon", greeting(12, null))
        assertEquals("Good evening", greeting(18, null))
    }

    @Test
    fun greeting_usesTheFirstNameWhenThereIsOne() {
        assertEquals("Good morning, Ada", greeting(9, " Ada Lovelace "))
        assertEquals("Good morning", greeting(9, "  "))
    }
}
