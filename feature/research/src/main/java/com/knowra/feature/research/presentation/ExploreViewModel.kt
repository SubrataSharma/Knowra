package com.knowra.feature.research.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.firebase.library.UserLibrary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ExploreViewModel @Inject constructor(private val library: UserLibrary) : ViewModel() {

    val followedTopics: StateFlow<List<String>> = library.topics()
        .map { topics -> topics.map { it.topicName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun follow(topic: String) {
        viewModelScope.launch { library.follow(topic) }
    }

    fun unfollow(topic: String) {
        viewModelScope.launch { library.unfollow(topic) }
    }
}
