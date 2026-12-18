package com.knowra.feature.home.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.database.entity.DevelopmentEntity
import com.knowra.core.database.entity.FollowedTopicEntity
import com.knowra.core.database.entity.TopicEntity
import com.knowra.feature.home.domain.usecase.GetDailyBriefingUseCase
import com.knowra.feature.home.domain.usecase.GetFollowedTopicsUseCase
import com.knowra.feature.home.domain.usecase.GetRecommendationsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val followedTopics: List<FollowedTopicEntity> = emptyList(),
    val dailyBriefing: List<DevelopmentEntity> = emptyList(),
    val recommendations: List<TopicEntity> = emptyList(),
    val isBriefingLoading: Boolean = true,
    val error: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    getFollowedTopicsUseCase: GetFollowedTopicsUseCase,
    getDailyBriefingUseCase: GetDailyBriefingUseCase,
    getRecommendationsUseCase: GetRecommendationsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        // Collect Followed Topics
        viewModelScope.launch {
            getFollowedTopicsUseCase()
                .catch { e -> _uiState.update { it.copy(error = e.message) } }
                .collect { topics ->
                    _uiState.update { it.copy(followedTopics = topics) }
                }
        }

        // Collect Personalized Daily Briefing
        viewModelScope.launch {
            getDailyBriefingUseCase()
                .catch { e -> 
                    _uiState.update { it.copy(error = e.message, isBriefingLoading = false) } 
                }
                .collect { briefing ->
                    _uiState.update { it.copy(dailyBriefing = briefing, isBriefingLoading = false) }
                }
        }

        // Collect Recommendations
        viewModelScope.launch {
            getRecommendationsUseCase()
                .catch { e -> _uiState.update { it.copy(error = e.message) } }
                .collect { recs ->
                    _uiState.update { it.copy(recommendations = recs) }
                }
        }
    }
}
