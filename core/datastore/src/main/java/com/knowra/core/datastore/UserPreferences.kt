package com.knowra.core.datastore

import com.knowra.core.common.model.VoiceLanguage

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class PersistedResearchMode {
    STANDARD,
    DEEP_RESEARCH,
    EXECUTIVE
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.ENGLISH,
    val isBriefingReminderOn: Boolean = false,
    val autoReadResponse: Boolean = false,
    val researchMode: PersistedResearchMode = PersistedResearchMode.DEEP_RESEARCH,
    val isOnboardingCompleted: Boolean = false
)
