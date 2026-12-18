package com.knowra.core.ai.usage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

data class DailyUsageStats(
    val dailyTokenConsumption: Int = 0,
    val maxDailyTokens: Int = 500_000,
    val totalRequestsToday: Int = 0,
    val estimatedCostMicros: Long = 0L
)

@Singleton
class TokenUsageTracker @Inject constructor() {

    private val _usage = MutableStateFlow(DailyUsageStats())
    val usage: StateFlow<DailyUsageStats> = _usage.asStateFlow()

    fun recordUsage(inputTokens: Int, outputTokens: Int, costMicros: Long = 0L) {
        _usage.update { current ->
            current.copy(
                dailyTokenConsumption = current.dailyTokenConsumption + inputTokens + outputTokens,
                totalRequestsToday = current.totalRequestsToday + 1,
                estimatedCostMicros = current.estimatedCostMicros + costMicros
            )
        }
    }

    fun hasAvailableQuota(): Boolean {
        val current = _usage.value
        return current.dailyTokenConsumption < current.maxDailyTokens
    }

    fun resetDaily() {
        _usage.value = DailyUsageStats()
    }
}
