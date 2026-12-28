package com.knowra.app.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

class BriefingReminderTest {
    private val eight = LocalTime.of(8, 0)

    @Test
    fun waitsUntilTheNextMorning() {
        val delay = { now: String -> BriefingReminder.untilNext(eight, ZonedDateTime.parse(now)) }
        assertEquals(Duration.ofMinutes(30), delay("2026-12-27T07:30:00+05:30[Asia/Kolkata]"))
        assertEquals(Duration.ofHours(24), delay("2026-12-27T08:00:00+05:30[Asia/Kolkata]"))
        assertEquals(Duration.ofHours(10), delay("2026-12-27T22:00:00+05:30[Asia/Kolkata]"))
    }
}
