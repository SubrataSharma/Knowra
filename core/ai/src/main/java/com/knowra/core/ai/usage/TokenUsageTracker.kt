package com.knowra.core.ai.usage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

data class DailyUsageStats(
    val dailyTokenConsumption: Int = 0,
    val maxDailyTokens: Int = 500_000,
    val totalRequestsToday: Int = 0,
    val estimatedCostMicros: Long = 0L,
    /** The name of the model that answered last. */
    val lastModel: String? = null
)

/** Keeps the day's usage when the app closes. */
interface UsageStore {
    fun load(): Pair<LocalDate, DailyUsageStats>?
    fun save(day: LocalDate, stats: DailyUsageStats)
}

/** Counts this phone's AI usage per calendar day. */
class TokenUsageTracker(
    private val store: UsageStore? = null,
    private val today: () -> LocalDate = LocalDate::now
) {
    private var day = today()
    private val _usage = MutableStateFlow(store?.load()?.takeIf { it.first == day }?.second ?: DailyUsageStats())
    val usage: StateFlow<DailyUsageStats> = _usage.asStateFlow()

    /** Call once per request, with its total. */
    @Synchronized
    fun recordUsage(inputTokens: Int, outputTokens: Int, costMicros: Long = 0L, modelName: String? = null) {
        startNewDayIfNeeded()
        val current = _usage.value
        _usage.value = current.copy(
            dailyTokenConsumption = current.dailyTokenConsumption + inputTokens + outputTokens,
            totalRequestsToday = current.totalRequestsToday + 1,
            estimatedCostMicros = current.estimatedCostMicros + costMicros,
            lastModel = modelName ?: current.lastModel
        )
        store?.save(day, _usage.value)
    }

    @Synchronized
    fun hasAvailableQuota(): Boolean {
        startNewDayIfNeeded()
        return _usage.value.dailyTokenConsumption < _usage.value.maxDailyTokens
    }

    @Synchronized
    fun startNewDayIfNeeded() {
        val now = today()
        if (now == day) return
        day = now
        _usage.value = DailyUsageStats()
    }
}
