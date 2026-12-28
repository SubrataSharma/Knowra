package com.knowra.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.ai.parsing.GroundedAnswer
import com.knowra.core.ai.parsing.toSavedList
import com.knowra.core.common.model.EvidenceStatus
import com.knowra.core.firebase.library.UserLibrary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class Briefing(val summary: String, val findings: List<String>, val evidenceStatus: EvidenceStatus)

data class HomeUiState(
    val topics: List<String> = emptyList(),
    /** Null until today's briefing has been made. */
    val briefing: Briefing? = null,
    val isLoading: Boolean = false
)

@HiltViewModel
class HomeViewModel @Inject constructor(library: UserLibrary) : ViewModel() {

    private val day = MutableStateFlow(LocalDate.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = combine(
        library.topics(),
        day.flatMapLatest(library::briefing)
    ) { topics, answer ->
        HomeUiState(
            topics = topics.map { it.topicName },
            briefing = answer?.let {
                Briefing(
                    // The numbered source list is in the chat, not here.
                    summary = GroundedAnswer.removeSourceNumbers(it.directAnswer ?: it.content),
                    findings = it.keyFindingsJson.toSavedList(),
                    evidenceStatus = EvidenceStatus.entries.find { status -> status.name == it.verificationStatus }
                        ?: EvidenceStatus.UNVERIFIED
                )
            }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(isLoading = true))

    /** Called whenever the screen appears, because the app can stay open past midnight. */
    fun refreshDay() {
        day.value = LocalDate.now()
    }
}
