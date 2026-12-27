package com.knowra.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.database.entity.SavedResearchEntity
import com.knowra.core.database.entity.UserNoteEntity
import com.knowra.core.firebase.library.UserLibrary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val savedAnswers: List<SavedResearchEntity> = emptyList(),
    val notes: List<UserNoteEntity> = emptyList(),
    val chats: List<ConversationEntity> = emptyList(),
    val isLoading: Boolean = false
)

@HiltViewModel
class LibraryViewModel @Inject constructor(private val library: UserLibrary) : ViewModel() {

    val uiState: StateFlow<LibraryUiState> = combine(library.savedAnswers(), library.notes(), library.chats()) { answers, notes, chats ->
        LibraryUiState(answers, notes, chats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState(isLoading = true))

    fun addNote(text: String) {
        viewModelScope.launch { library.addNote(text) }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch { library.deleteNote(id) }
    }

    fun remove(answerId: String) {
        viewModelScope.launch { library.removeAnswer(answerId) }
    }
}
