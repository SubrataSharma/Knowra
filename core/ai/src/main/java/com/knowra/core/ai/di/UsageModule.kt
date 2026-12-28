package com.knowra.core.ai.di

import android.content.Context
import com.knowra.core.ai.usage.DailyUsageStats
import com.knowra.core.ai.usage.TokenUsageTracker
import com.knowra.core.ai.usage.UsageStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object UsageModule {
    @Provides
    @Singleton
    fun provideTokenUsageTracker(@ApplicationContext context: Context): TokenUsageTracker =
        TokenUsageTracker(PreferencesUsageStore(context))
}

private class PreferencesUsageStore(context: Context) : UsageStore {
    private val preferences = context.getSharedPreferences("ai_usage", Context.MODE_PRIVATE)

    override fun load(): Pair<LocalDate, DailyUsageStats>? {
        val day = preferences.getString("day", null) ?: return null
        return LocalDate.parse(day) to DailyUsageStats(
            dailyTokenConsumption = preferences.getInt("tokens", 0),
            totalRequestsToday = preferences.getInt("requests", 0),
            estimatedCostMicros = preferences.getLong("cost_micros", 0L),
            lastModel = preferences.getString("last_model", null)
        )
    }

    override fun save(day: LocalDate, stats: DailyUsageStats) {
        preferences.edit()
            .putString("day", day.toString())
            .putInt("tokens", stats.dailyTokenConsumption)
            .putInt("requests", stats.totalRequestsToday)
            .putLong("cost_micros", stats.estimatedCostMicros)
            .putString("last_model", stats.lastModel)
            .apply()
    }
}
