package com.knowra.feature.profile.presentation

import androidx.lifecycle.ViewModel
import com.knowra.core.ai.usage.DailyUsageStats
import com.knowra.core.ai.usage.TokenUsageTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    tokenUsageTracker: TokenUsageTracker
) : ViewModel() {

    val usageStats: StateFlow<DailyUsageStats> = tokenUsageTracker.usage

    init {
        tokenUsageTracker.startNewDayIfNeeded()
    }
}
