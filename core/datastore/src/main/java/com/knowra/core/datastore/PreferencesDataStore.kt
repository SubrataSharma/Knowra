package com.knowra.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.knowra.core.common.model.VoiceLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object PreferencesKeys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val BRIEFING_REMINDER = booleanPreferencesKey("briefing_reminder")
        val AUTO_READ_RESPONSE = booleanPreferencesKey("auto_read_response")
        val RESEARCH_MODE = stringPreferencesKey("research_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val userPreferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { preferences ->
            val themeModeStr = preferences[PreferencesKeys.THEME_MODE] ?: ThemeMode.SYSTEM.name
            val themeMode = runCatching { ThemeMode.valueOf(themeModeStr) }.getOrDefault(ThemeMode.SYSTEM)

            val speechRate = preferences[PreferencesKeys.SPEECH_RATE] ?: 1.0f
            val speechPitch = preferences[PreferencesKeys.SPEECH_PITCH] ?: 1.0f
            val autoRead = preferences[PreferencesKeys.AUTO_READ_RESPONSE] ?: false

            val researchModeStr = preferences[PreferencesKeys.RESEARCH_MODE] ?: PersistedResearchMode.DEEP_RESEARCH.name
            val researchMode = runCatching { PersistedResearchMode.valueOf(researchModeStr) }
                .getOrDefault(PersistedResearchMode.DEEP_RESEARCH)

            val onboardingCompleted = preferences[PreferencesKeys.ONBOARDING_COMPLETED] ?: false

            UserPreferences(
                themeMode = themeMode,
                speechRate = speechRate,
                speechPitch = speechPitch,
                voiceLanguage = VoiceLanguage.of(preferences[PreferencesKeys.VOICE_LANGUAGE]),
                isBriefingReminderOn = preferences[PreferencesKeys.BRIEFING_REMINDER] ?: false,
                autoReadResponse = autoRead,
                researchMode = researchMode,
                isOnboardingCompleted = onboardingCompleted
            )
        }

    suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun setSpeechRate(rate: Float) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.SPEECH_RATE] = rate
        }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.SPEECH_PITCH] = pitch
        }
    }

    suspend fun setVoiceLanguage(language: VoiceLanguage) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.VOICE_LANGUAGE] = language.code
        }
    }

    suspend fun setBriefingReminder(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.BRIEFING_REMINDER] = enabled
        }
    }

    suspend fun setAutoReadResponse(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_READ_RESPONSE] = enabled
        }
    }

    suspend fun setResearchMode(mode: PersistedResearchMode) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.RESEARCH_MODE] = mode.name
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { preferences ->
            preferences[PreferencesKeys.ONBOARDING_COMPLETED] = completed
        }
    }
}
