package com.knowra.feature.chat.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.usage.DailyUsageStats
import com.knowra.core.ai.usage.TokenUsageTracker
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.onFailure
import com.knowra.core.common.onSuccess
import com.knowra.feature.chat.domain.model.Message
import com.knowra.feature.chat.domain.usecase.DeleteConversationUseCase
import com.knowra.feature.chat.domain.usecase.ObserveConversationsUseCase
import com.knowra.feature.chat.domain.usecase.ObserveMessagesUseCase
import com.knowra.feature.chat.domain.usecase.ResearchStreamEvent
import com.knowra.feature.chat.domain.usecase.SendResearchMessageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ResearchMode(val title: String) {
    STANDARD("Synthesizer"),
    DEEP_RESEARCH("Deep Research"),
    EXECUTIVE("Executive Brief")
}

/** The steps of a spoken conversation, which repeat until it ends: listen, think, speak, listen... */
enum class VoicePhase { OFF, LISTENING, THINKING, SPEAKING }

data class ChatScreenUiState(
    val activeConversationId: String? = null,
    val selectedMode: ResearchMode = ResearchMode.DEEP_RESEARCH,
    val isGenerating: Boolean = false,
    val currentStreamingText: String = "",
    val errorMessage: String? = null,
    val lastConversationId: String? = null,
    val voicePhase: VoicePhase = VoicePhase.OFF,
    val spokenAnswer: String = ""
)

@HiltViewModel
class AskKnowraViewModel @Inject constructor(
    private val observeConversationsUseCase: ObserveConversationsUseCase,
    private val observeMessagesUseCase: ObserveMessagesUseCase,
    private val deleteConversationUseCase: DeleteConversationUseCase,
    private val sendResearchMessageUseCase: SendResearchMessageUseCase,
    val tokenUsageTracker: TokenUsageTracker
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatScreenUiState())
    val uiState: StateFlow<ChatScreenUiState> = _uiState.asStateFlow()

    val usageStats: StateFlow<DailyUsageStats> = tokenUsageTracker.usage

    private val activeConversationId = MutableStateFlow<String?>(null)

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var observeMessagesJob: Job? = null

    init {
        // The app opens ready for a new question. The latest chat is one tap away.
        viewModelScope.launch {
            observeConversationsUseCase().collect { conversations ->
                _uiState.update { it.copy(lastConversationId = conversations.firstOrNull()?.id) }
            }
        }
    }

    fun openLastConversation() {
        _uiState.value.lastConversationId?.let(::selectConversation)
    }

    fun selectConversation(conversationId: String) {
        activeConversationId.value = conversationId
        _uiState.update { it.copy(activeConversationId = conversationId) }

        observeMessagesJob?.cancel()
        observeMessagesJob = viewModelScope.launch {
            observeMessagesUseCase(conversationId).collect { msgList ->
                if (msgList.isNotEmpty() || _messages.value.isEmpty()) {
                    _messages.value = msgList
                }
            }
        }
    }

    fun selectMode(mode: ResearchMode) {
        _uiState.update { it.copy(selectedMode = mode) }
    }

    /** Clears the screen. The new chat is saved once its first question is sent. */
    fun startNewConversation() {
        cancelGeneration()
        observeMessagesJob?.cancel()
        activeConversationId.value = null
        _messages.value = emptyList()
        _uiState.update { it.copy(activeConversationId = null, errorMessage = null) }
    }

    fun deleteCurrentConversation() {
        val currentId = activeConversationId.value ?: return
        viewModelScope.launch {
            cancelGeneration()
            deleteConversationUseCase(currentId)
                .onSuccess {
                    activeConversationId.value = null
                    _messages.value = emptyList()
                    _uiState.update { it.copy(activeConversationId = null) }
                }
                .onFailure { error, _ ->
                    _uiState.update { it.copy(errorMessage = ErrorMapper.toUserFriendlyMessage(error)) }
                }
        }
    }

    /** Starts a spoken conversation, or interrupts the answer being read to ask the next question. */
    fun startListening() {
        if (_uiState.value.isGenerating) return
        _uiState.update { it.copy(voicePhase = VoicePhase.LISTENING, errorMessage = null) }
    }

    /** Sends what was heard straight away. The answer will be read aloud. */
    fun onHeard(question: String) {
        if (_uiState.value.voicePhase != VoicePhase.LISTENING) return
        _uiState.update { it.copy(voicePhase = VoicePhase.THINKING) }
        sendMessage(question)
    }

    /** The answer was read to the end, so it's the user's turn again. */
    fun onAnswerSpoken() {
        if (_uiState.value.voicePhase == VoicePhase.SPEAKING) startListening()
    }

    fun endVoiceConversation() {
        if (_uiState.value.voicePhase == VoicePhase.THINKING) cancelGeneration()
        _uiState.update { it.copy(voicePhase = VoicePhase.OFF) }
    }

    fun sendMessage(prompt: String) {
        if (prompt.isBlank() || _uiState.value.isGenerating) return

        val tier = when (_uiState.value.selectedMode) {
            ResearchMode.STANDARD -> ModelTier.EVERYDAY_CONVERSATION
            ResearchMode.DEEP_RESEARCH -> ModelTier.COMPLEX_RESEARCH
            ResearchMode.EXECUTIVE -> ModelTier.SUMMARIZATION
        }

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    currentStreamingText = "",
                    errorMessage = null
                )
            }

            try {
                sendResearchMessageUseCase(
                    prompt = prompt,
                    targetConversationId = activeConversationId.value,
                    tier = tier
                ).collect { event ->
                    when (event) {
                        is ResearchStreamEvent.UserMessageCreated -> {
                            if (activeConversationId.value != event.conversation.id) {
                                selectConversation(event.conversation.id)
                            }
                            _messages.update { current ->
                                if (current.none { it.id == event.userMessage.id }) current + event.userMessage else current
                            }
                        }
                        is ResearchStreamEvent.StreamingChunk -> {
                            _uiState.update { it.copy(currentStreamingText = event.accumulatedText) }
                        }
                        is ResearchStreamEvent.Completed -> {
                            _messages.update { current ->
                                if (current.none { it.id == event.assistantMessage.id }) current + event.assistantMessage else current
                            }
                            _uiState.update {
                                val isVoice = it.voicePhase == VoicePhase.THINKING
                                it.copy(
                                    isGenerating = false,
                                    currentStreamingText = "",
                                    voicePhase = if (isVoice) VoicePhase.SPEAKING else it.voicePhase,
                                    spokenAnswer = if (isVoice) event.assistantMessage.spokenAnswer() else it.spokenAnswer
                                )
                            }
                        }
                        is ResearchStreamEvent.Interrupted -> {
                            _messages.update { current ->
                                if (current.none { it.id == event.assistantMessage.id }) current + event.assistantMessage else current
                            }
                            _uiState.update {
                                it.copy(
                                    isGenerating = false,
                                    currentStreamingText = ""
                                )
                            }
                        }
                        is ResearchStreamEvent.Failed -> {
                            _uiState.update {
                                it.copy(
                                    isGenerating = false,
                                    currentStreamingText = "",
                                    errorMessage = ErrorMapper.toUserFriendlyMessage(event.error)
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                // Preserved structured cancellation
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        currentStreamingText = ""
                    )
                }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        currentStreamingText = "",
                        errorMessage = e.localizedMessage ?: "Inference error occurred."
                    )
                }
            } finally {
                _uiState.update {
                    // Still thinking here means that no answer came, so there is nothing to read.
                    val gotNoAnswer = it.voicePhase == VoicePhase.THINKING
                    it.copy(
                        isGenerating = false,
                        currentStreamingText = "",
                        voicePhase = if (gotNoAnswer) VoicePhase.OFF else it.voicePhase
                    )
                }
            }
        }
    }

    fun cancelGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        _uiState.update {
            it.copy(
                isGenerating = false,
                currentStreamingText = ""
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
