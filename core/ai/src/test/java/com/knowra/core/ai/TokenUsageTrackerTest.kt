package com.knowra.core.ai

import com.knowra.core.ai.usage.DailyUsageStats
import com.knowra.core.ai.usage.TokenUsageTracker
import com.knowra.core.ai.usage.UsageStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TokenUsageTrackerTest {
    private var today = LocalDate.of(2026, 12, 27)
    private val store = object : UsageStore {
        var saved: Pair<LocalDate, DailyUsageStats>? = null
        override fun load() = saved
        override fun save(day: LocalDate, stats: DailyUsageStats) { saved = day to stats }
    }

    private fun tracker() = TokenUsageTracker(store) { today }

    @Test
    fun usage_isKeptWhenTheAppRestarts() {
        tracker().recordUsage(100, 50)
        assertEquals(150, tracker().usage.value.dailyTokenConsumption)
        assertEquals(1, tracker().usage.value.totalRequestsToday)
    }

    @Test
    fun usage_startsAgainTheNextDay() {
        val tracker = tracker()
        tracker.recordUsage(300_000, 300_000)
        assertFalse(tracker.hasAvailableQuota())

        today = today.plusDays(1)
        assertTrue(tracker.hasAvailableQuota())
        assertEquals(0, tracker.usage.value.dailyTokenConsumption)
        assertEquals(0, tracker().usage.value.dailyTokenConsumption)
    }
}
