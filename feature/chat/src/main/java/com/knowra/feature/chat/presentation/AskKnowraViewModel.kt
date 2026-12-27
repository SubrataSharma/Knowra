package com.knowra.feature.chat.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.usage.DailyUsageStats
import com.knowra.core.ai.usage.TokenUsageTracker
import com.knowra.core.ai.parsing.encodeSourceNames
import com.knowra.core.common.ErrorMapper
import com.knowra.core.common.Result
import com.knowra.core.common.model.DailyBriefing
import com.knowra.core.common.onFailure
import com.knowra.core.common.onSuccess
import com.knowra.core.database.entity.UserNoteEntity
import com.knowra.core.firebase.library.UserLibrary
import com.knowra.feature.chat.domain.model.Message
import com.knowra.feature.chat.domain.model.MessageStatus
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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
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
    val spokenAnswer: String = "",
    val spokenAnswerSuggestionsHtml: String? = null
)

@HiltViewModel
class AskKnowraViewModel @Inject constructor(
    private val observeConversationsUseCase: ObserveConversationsUseCase,
    private val observeMessagesUseCase: ObserveMessagesUseCase,
    private val deleteConversationUseCase: DeleteConversationUseCase,
    private val sendResearchMessageUseCase: SendResearchMessageUseCase,
    val tokenUsageTracker: TokenUsageTracker,
    private val library: UserLibrary
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatScreenUiState())
    val uiState: StateFlow<ChatScreenUiState> = _uiState.asStateFlow()

    val usageStats: StateFlow<DailyUsageStats> = tokenUsageTracker.usage

    private val activeConversationId = MutableStateFlow<String?>(null)

    private val _messages = MutableStateFlow<List<Message>>(emptyList())
    val messages: StateFlow<List<Message>> = _messages.asStateFlow()

    private var activeGenerationJob: Job? = null
    private var observeMessagesJob: Job? = null
    private var commandJob: Job? = null

    /** Set while the next words answer whether all chats should be deleted. */
    private var isConfirmingClear = false

    init {
        // The app opens ready for a new question. The latest chat is one tap away.
        viewModelScope.launch {
            var earlierIds = emptySet<String>()
            observeConversationsUseCase().collect { conversations ->
                val ids = conversations.map { it.id }.toSet()
                // The history was cleared on another screen, so this chat is gone too.
                if (activeConversationId.value.let { it in earlierIds && it !in ids }) startNewConversation()
                earlierIds = ids
                _uiState.update { it.copy(lastConversationId = conversations.firstOrNull()?.id) }
            }
        }
    }

    val savedAnswerIds: StateFlow<Set<String>> = library.savedAnswers()
        .map { answers -> answers.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    fun begin(start: AskStart) {
        when (start) {
            AskStart.Listen -> startListening()
            is AskStart.Ask -> {
                _uiState.update { it.copy(voicePhase = VoicePhase.THINKING) }
                sendMessage(start.question)
            }
            AskStart.PlayBriefing -> thinkThenSay { playBriefing() }
            is AskStart.ReadSaved -> thinkThenSay { readSaved(start.answerId) }
            is AskStart.OpenChat -> selectConversation(start.conversationId)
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
        if (isConfirmingClear) {
            isConfirmingClear = false
            when (parseYesOrNo(question)) {
                true -> return thinkThenSay { clearChats() }
                false -> return thinkThenSay { SpokenReplies.NOTHING_DELETED }
                null -> Unit
            }
        }
        when (val command = parseVoiceCommand(question)) {
            null -> {
                _uiState.update { it.copy(voicePhase = VoicePhase.THINKING) }
                sendMessage(question)
            }
            VoiceCommand.End -> endVoiceConversation()
            else -> thinkThenSay { run(command) }
        }
    }

    /** Says what [reply] returns, unless the conversation is ended first. Null means it says something itself. */
    private fun thinkThenSay(reply: suspend () -> String?) {
        _uiState.update { it.copy(voicePhase = VoicePhase.THINKING, errorMessage = null) }
        commandJob?.cancel()
        commandJob = viewModelScope.launch {
            val text = reply() ?: return@launch
            _uiState.update {
                if (it.voicePhase != VoicePhase.THINKING) it
                else it.copy(
                    voicePhase = VoicePhase.SPEAKING,
                    spokenAnswer = cleanForSpeech(text),
                    spokenAnswerSuggestionsHtml = null
                )
            }
        }
    }

    private suspend fun run(command: VoiceCommand): String? = when (command) {
        VoiceCommand.SaveAnswer -> {
            val answer = lastAnswer()
            when {
                answer == null -> SpokenReplies.NOTHING_TO_SAVE
                answer.id in savedAnswerIds.value -> SpokenReplies.ALREADY_SAVED
                else -> {
                    save(answer)
                    SpokenReplies.SAVED
                }
            }
        }
        VoiceCommand.RepeatAnswer -> lastAnswer()?.spokenAnswer() ?: SpokenReplies.NOTHING_TO_REPEAT
        VoiceCommand.PlayBriefing -> playBriefing()
        VoiceCommand.ListTopics -> library.topics().first().map { it.topicName }
            .ifEmpty { null }?.let(SpokenReplies::topics) ?: SpokenReplies.NO_TOPICS
        VoiceCommand.ListSavedAnswers -> library.savedAnswers().first().map { it.title }
            .ifEmpty { null }?.let(SpokenReplies::savedAnswers) ?: SpokenReplies.NOTHING_SAVED
        VoiceCommand.ReadSavedAnswer ->
            library.savedAnswers().first().firstOrNull()?.let { readSaved(it.id) } ?: SpokenReplies.NOTHING_SAVED
        VoiceCommand.ContinueLastChat -> library.chats().first().firstOrNull()?.let { chat ->
            startNewConversation()
            selectConversation(chat.id)
            SpokenReplies.lastChat(chat.title)
        } ?: SpokenReplies.NO_CHATS
        VoiceCommand.NewChat -> {
            startNewConversation()
            SpokenReplies.NEW_CHAT
        }
        is VoiceCommand.Follow -> when {
            command.topic == null || !library.follow(command.topic) -> SpokenReplies.WHICH_TOPIC_TO_FOLLOW
            else -> SpokenReplies.following(command.topic)
        }
        is VoiceCommand.Unfollow -> when {
            command.topic == null -> SpokenReplies.WHICH_TOPIC_TO_UNFOLLOW
            library.unfollow(command.topic) -> SpokenReplies.unfollowed(command.topic)
            else -> SpokenReplies.wasNotFollowing(command.topic)
        }
        is VoiceCommand.AddNote -> when {
            command.text == null || !library.addNote(command.text) -> SpokenReplies.WHAT_TO_NOTE
            else -> SpokenReplies.noted(command.text)
        }
        VoiceCommand.ListNotes -> library.notes().first().map { it.content }
            .ifEmpty { null }?.let(SpokenReplies::notes) ?: SpokenReplies.NO_NOTES
        VoiceCommand.DeleteLastNote ->
            library.notes().first().firstOrNull()?.let { deleteNote(it) } ?: SpokenReplies.NO_NOTES
        is VoiceCommand.DeleteNote -> {
            val matches = library.findNotes(command.about)
            when (matches.size) {
                0 -> SpokenReplies.NO_SUCH_NOTE
                1 -> deleteNote(matches.first())
                else -> SpokenReplies.severalNotesMatch(matches.size)
            }
        }
        is VoiceCommand.FindInLibrary -> SpokenReplies.knownAbout(
            subject = command.subject,
            notes = library.findNotes(command.subject).map { it.content },
            answers = library.findSavedAnswers(command.subject).map { it.title to it.summary }
        )
        VoiceCommand.ClearChats -> {
            isConfirmingClear = true
            SpokenReplies.CONFIRM_CLEARING_CHATS
        }
        VoiceCommand.End -> null
    }

    private suspend fun deleteNote(note: UserNoteEntity): String {
        library.deleteNote(note.id)
        return SpokenReplies.noteDeleted(note.content)
    }

    private suspend fun clearChats(): String = when (val result = library.clearChats()) {
        is Result.Failure -> ErrorMapper.toUserFriendlyMessage(result.error)
        else -> {
            startNewConversation()
            SpokenReplies.CHATS_CLEARED
        }
    }

    /** Reads today's briefing, and asks Gemini for it first if it hasn't been made yet. */
    private suspend fun playBriefing(): String? {
        val topics = library.topics().first()
        if (topics.isEmpty()) return SpokenReplies.NO_TOPICS
        val briefingId = library.briefingId(LocalDate.now(), topics)
        val finished = observeMessagesUseCase(briefingId).first()
            .lastOrNull { it.role == "ASSISTANT" && it.status == MessageStatus.COMPLETED }
        if (_uiState.value.voicePhase != VoicePhase.THINKING) return null

        startNewConversation()
        selectConversation(briefingId)
        if (finished != null) return finished.briefingSpeech()
        sendMessage(
            prompt = DailyBriefing.question(topics.map { it.topicName }),
            title = DailyBriefing.TITLE,
            speech = Message::briefingSpeech
        )
        return null
    }

    private suspend fun readSaved(answerId: String): String {
        val saved = library.savedAnswers().first().find { it.id == answerId }
            ?: return SpokenReplies.SAVED_ANSWER_GONE
        library.chatOfAnswer(answerId)?.let(::selectConversation)
        return listOfNotNull(saved.directAnswer ?: saved.summary, saved.detailedExplanation).joinToString("\n")
    }

    private fun lastAnswer(): Message? = _messages.value.lastOrNull { it.role == "ASSISTANT" }

    fun toggleSaved(answer: Message) {
        viewModelScope.launch {
            if (answer.id in savedAnswerIds.value) library.removeAnswer(answer.id) else save(answer)
        }
    }

    private suspend fun save(answer: Message) {
        val question = _messages.value.takeWhile { it.id != answer.id }.lastOrNull { it.role == "USER" }
        val research = answer.researchResponse
        library.saveAnswer(
            id = answer.id,
            question = question?.content ?: answer.content.take(60),
            answer = research?.directAnswer?.ifBlank { null } ?: answer.content,
            details = research?.let { (listOf(it.detailedExplanation) + it.keyFindings.map { f -> "- $f" }) }
                ?.filter { it.isNotBlank() }?.joinToString("\n").orEmpty(),
            sources = encodeSourceNames(research?.citations.orEmpty()),
            evidenceStatus = (research?.evidenceStatus ?: EvidenceStatus.UNVERIFIED).name
        )
    }

    /** The answer was read to the end, so it's the user's turn again. */
    fun onAnswerSpoken() {
        if (_uiState.value.voicePhase == VoicePhase.SPEAKING) startListening()
    }

    fun endVoiceConversation() {
        commandJob?.cancel()
        isConfirmingClear = false
        if (_uiState.value.voicePhase == VoicePhase.THINKING) cancelGeneration()
        _uiState.update { it.copy(voicePhase = VoicePhase.OFF) }
    }

    /** [speech] is what is read aloud of the answer in a spoken conversation. */
    fun sendMessage(prompt: String, title: String? = null, speech: (Message) -> String = Message::spokenAnswer) {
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
                    tier = tier,
                    title = title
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
                                    spokenAnswer = if (isVoice) speech(event.assistantMessage) else it.spokenAnswer,
                                    spokenAnswerSuggestionsHtml =
                                        if (isVoice) event.assistantMessage.researchResponse?.searchSuggestionsHtml else null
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
