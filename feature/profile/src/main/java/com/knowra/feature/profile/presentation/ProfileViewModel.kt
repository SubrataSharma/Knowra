package com.knowra.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.ai.usage.DailyUsageStats
import com.knowra.core.ai.usage.TokenUsageTracker
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.onFailure
import com.knowra.core.common.onSuccess
import com.knowra.core.common.model.VoiceLanguage
import com.knowra.core.datastore.PreferencesDataStore
import com.knowra.core.datastore.UserPreferences
import com.knowra.core.firebase.library.UserLibrary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    tokenUsageTracker: TokenUsageTracker,
    private val library: UserLibrary,
    private val preferences: PreferencesDataStore
) : ViewModel() {

    val usageStats: StateFlow<DailyUsageStats> = tokenUsageTracker.usage

    val settings: StateFlow<UserPreferences> =
        preferences.userPreferences.stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { preferences.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { preferences.setSpeechPitch(pitch) }
    }

    fun setLanguage(language: VoiceLanguage) {
        viewModelScope.launch { preferences.setVoiceLanguage(language) }
    }

    fun setBriefingReminder(isOn: Boolean) {
        viewModelScope.launch { preferences.setBriefingReminder(isOn) }
    }

    init {
        tokenUsageTracker.startNewDayIfNeeded()
    }

    /** Writes the library to the file the person chose. */
    fun exportTo(openFile: () -> OutputStream?, onDone: (message: String) -> Unit) {
        viewModelScope.launch {
            val isSaved = try {
                val text = library.export()
                withContext(Dispatchers.IO) { openFile()?.use { it.write(text.toByteArray()) } != null }
            } catch (e: IOException) {
                false
            }
            onDone(if (isSaved) "Your library was exported." else "The file couldn't be saved. Please try again.")
        }
    }

    fun clearChats(onDone: (message: String) -> Unit) {
        viewModelScope.launch {
            library.clearChats()
                .onSuccess { onDone("All chats were deleted.") }
                .onFailure { error, _ -> onDone("Nothing was deleted. ${ErrorMapper.toUserFriendlyMessage(error)}") }
        }
    }
}
