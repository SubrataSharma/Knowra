package com.knowra.feature.chat

import com.knowra.core.ai.contract.AIException
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.AIResponseChunk
import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.contract.GroundedClaim
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ProviderStatus
import com.knowra.core.ai.contract.SearchGrounding
import com.knowra.core.ai.contract.TokenUsage
import com.knowra.core.ai.contract.WebSource
import com.knowra.core.ai.usage.TokenUsageTracker
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.database.dao.ChatMessageDao
import com.knowra.core.database.dao.ConversationDao
import com.knowra.core.database.dao.FollowedTopicDao
import com.knowra.core.database.dao.SavedResearchDao
import com.knowra.core.database.dao.UserNoteDao
import com.knowra.core.database.entity.UserNoteEntity
import com.knowra.core.database.entity.FollowedTopicEntity
import com.knowra.core.database.entity.SavedResearchEntity
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.knowra.core.datastore.PreferencesDataStore
import com.knowra.core.firebase.library.UserLibrary
import com.knowra.feature.chat.presentation.AskStart
import com.knowra.core.database.entity.ChatMessageEntity
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.common.auth.AuthRepository
import com.knowra.core.common.auth.AuthState
import com.knowra.core.common.auth.AuthUser
import com.knowra.feature.chat.data.repository.ChatRepositoryImpl
import com.knowra.core.ai.parsing.decodeSourceNames
import com.knowra.feature.chat.domain.model.MessageStatus
import com.knowra.feature.chat.domain.usecase.DeleteConversationUseCase
import com.knowra.feature.chat.domain.usecase.ObserveConversationsUseCase
import com.knowra.feature.chat.domain.usecase.ObserveMessagesUseCase
import com.knowra.feature.chat.domain.usecase.SendResearchMessageUseCase
import com.knowra.feature.chat.presentation.AskKnowraViewModel
import com.knowra.feature.chat.presentation.VoicePhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AskKnowraViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val fakeAuthRepo = FakeAuthRepository()
    private val fakeConversationDao = FakeConversationDao()
    private val fakeChatMessageDao = FakeChatMessageDao()
    private val fakeLlmProvider = FakeLLMProvider()
    private val tokenUsageTracker = TokenUsageTracker()

    private lateinit var chatRepository: ChatRepositoryImpl
    private lateinit var viewModel: AskKnowraViewModel
    private val preferences = PreferencesDataStore(FakeDataStore())
    private val library =
        UserLibrary(
            FakeSavedResearchDao(), FakeFollowedTopicDao(), fakeConversationDao, fakeChatMessageDao, FakeUserNoteDao(), fakeAuthRepo,
            preferences
        )

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(testDispatcher)
        fakeAuthRepo.signInWithEmail("tester@knowra.ai", "pass123")
        chatRepository = ChatRepositoryImpl(fakeConversationDao, fakeChatMessageDao)

        viewModel = AskKnowraViewModel(
            observeConversationsUseCase = ObserveConversationsUseCase(chatRepository, fakeAuthRepo),
            observeMessagesUseCase = ObserveMessagesUseCase(chatRepository, fakeAuthRepo),
            deleteConversationUseCase = DeleteConversationUseCase(chatRepository, fakeAuthRepo),
            sendResearchMessageUseCase = SendResearchMessageUseCase(
                chatRepository = chatRepository,
                llmProvider = fakeLlmProvider,
                authRepository = fakeAuthRepo,
                tokenUsageTracker = tokenUsageTracker,
                library = library
            ),
            tokenUsageTracker = tokenUsageTracker,
            library = library,
            preferences = preferences
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun sendMessage_persistsUserMessageAndStreamsAssistantResponse() = runTest {
        viewModel.sendMessage("Explain sparse attention")
        advanceUntilIdle()

        val messages = viewModel.messages.value
        assertEquals(2, messages.size)

        assertEquals("USER", messages[0].role)
        assertEquals("Explain sparse attention", messages[0].content)

        assertEquals("ASSISTANT", messages[1].role)
        assertTrue(messages[1].content.contains("Sparse attention models"))
        assertNotNull(messages[1].researchResponse)
    }

    @Test
    fun cancelGeneration_resetsGeneratingState() = runTest {
        viewModel.sendMessage("Explain quantum computing")
        viewModel.cancelGeneration()
        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertFalse(uiState.isGenerating)
        assertEquals("", uiState.currentStreamingText)
    }

    @Test
    fun voiceConversation_sendsWhatWasHeard_speaksTheAnswer_thenListensAgain() = runTest {
        viewModel.startListening()
        assertEquals(VoicePhase.LISTENING, viewModel.uiState.value.voicePhase)

        viewModel.onHeard("Explain sparse attention")
        assertEquals(VoicePhase.THINKING, viewModel.uiState.value.voicePhase)
        advanceUntilIdle()

        assertEquals("Explain sparse attention", viewModel.messages.value.first().content)
        assertEquals(VoicePhase.SPEAKING, viewModel.uiState.value.voicePhase)
        assertTrue(viewModel.uiState.value.spokenAnswer.startsWith("Sparse attention models"))

        viewModel.onAnswerSpoken()
        assertEquals(VoicePhase.LISTENING, viewModel.uiState.value.voicePhase)
    }

    @Test
    fun voiceConversation_sendsEarlierTurnsAsHistoryWithoutRepeatingTheQuestion() = runTest {
        viewModel.startListening()
        viewModel.onHeard("First question")
        advanceUntilIdle()
        viewModel.onAnswerSpoken()
        viewModel.onHeard("Second question")
        advanceUntilIdle()

        val request = fakeLlmProvider.lastRequest!!
        assertEquals("Second question", request.prompt)
        assertTrue(request.history.any { it.content == "First question" })
        assertFalse(request.history.any { it.content == "Second question" })
    }

    @Test
    fun voiceConversation_saysWhyNoAnswerComes() = runTest {
        viewModel.tokenUsageTracker.recordUsage(300_000, 300_000)
        viewModel.startListening()
        viewModel.onHeard("Another question")
        advanceUntilIdle()

        assertEquals(VoicePhase.SPEAKING, viewModel.uiState.value.voicePhase)
        assertEquals("Today's limit for questions is reached. It starts again tomorrow.", viewModel.uiState.value.spokenAnswer)
        assertNotNull(viewModel.uiState.value.errorMessage)
    }

    @Test
    fun endVoiceConversation_whileThinking_stopsTheAnswer() = runTest {
        viewModel.startListening()
        viewModel.onHeard("Explain sparse attention")
        viewModel.endVoiceConversation()
        advanceUntilIdle()

        assertEquals(VoicePhase.OFF, viewModel.uiState.value.voicePhase)
        assertFalse(viewModel.uiState.value.isGenerating)
    }

    @Test
    fun newChat_startsEmpty_andTheLastChatCanBeOpened() = runTest {
        viewModel.sendMessage("Explain sparse attention")
        advanceUntilIdle()
        viewModel.startNewConversation()
        advanceUntilIdle()
        assertTrue(viewModel.messages.value.isEmpty())

        viewModel.openLastConversation()
        advanceUntilIdle()
        assertEquals("Explain sparse attention", viewModel.messages.value.first().content)
    }

    @Test
    fun answer_usesGoogleSearch_andCountsItsTokensOnce() = runTest {
        viewModel.sendMessage("Explain sparse attention")
        advanceUntilIdle()

        assertTrue(fakeLlmProvider.lastRequest!!.enableSearchGrounding)
        assertEquals(70, tokenUsageTracker.usage.value.dailyTokenConsumption)
        assertEquals(1, tokenUsageTracker.usage.value.totalRequestsToday)
    }

    @Test
    fun reopenedChat_keepsTheRatingAndSourceNames_withoutLinks() = runTest {
        viewModel.sendMessage("Explain sparse attention")
        advanceUntilIdle()
        val shown = viewModel.messages.value.last()
        assertEquals("https://example.com/1", shown.researchResponse!!.citations.first().url)

        // A new repository is what the app has after a restart.
        val reopened = ChatRepositoryImpl(fakeConversationDao, fakeChatMessageDao)
            .observeMessages(shown.conversationId, shown.userId).first().last().researchResponse!!
        assertEquals(shown.researchResponse!!.evidenceStatus, reopened.evidenceStatus)
        assertEquals(EvidenceStatus.SUPPORTED, reopened.evidenceStatus)
        assertEquals(listOf("nature.com", "arxiv.org"), reopened.citations.map { it.title })
        assertTrue(reopened.citations.all { it.url == null })
        assertEquals(shown.researchResponse!!.keyFindings, reopened.keyFindings)
    }

    @Test
    fun stoppedAnswer_isSaved_andItsTokensCount() = runTest {
        fakeLlmProvider.stopsHalfway = true
        viewModel.sendMessage("Explain sparse attention")
        advanceUntilIdle()
        viewModel.cancelGeneration()
        advanceUntilIdle()

        val saved = viewModel.messages.value.last()
        assertEquals("ASSISTANT", saved.role)
        assertEquals(MessageStatus.INTERRUPTED, saved.status)
        assertTrue(saved.content.startsWith("Sparse attention models"))
        assertEquals(30, tokenUsageTracker.usage.value.dailyTokenConsumption)
    }

    @Test
    fun answersRatedBeforeGoogleSearch_areUnverified() {
        assertNull(decodeSourceNames("1:src-1:Made-up Paper:Journal"))
        assertNull(decodeSourceNames(null))
    }

    @Test
    fun typedQuestion_isNotSpoken() = runTest {
        viewModel.sendMessage("Explain sparse attention")
        advanceUntilIdle()
        assertEquals(VoicePhase.OFF, viewModel.uiState.value.voicePhase)
    }

    @Test
    fun quotaExceeded_setsErrorMessage() = runTest {
        viewModel.tokenUsageTracker.recordUsage(300_000, 300_000)

        viewModel.sendMessage("Another expensive query")
        advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertNotNull(uiState.errorMessage)
        assertTrue(uiState.errorMessage?.contains("daily limit") == true)
    }

    /** Says [words] and returns the reply. The conversation has to be listening or speaking. */
    private fun TestScope.say(words: String): String {
        viewModel.startListening()
        viewModel.onHeard(words)
        advanceUntilIdle()
        return viewModel.uiState.value.spokenAnswer
    }

    @Test
    fun saveThis_keepsTheLastAnswer_once_withoutAskingGemini() = runTest {
        assertEquals("There's no answer to save yet.", say("Save this"))
        say("Explain sparse attention")
        val requests = fakeLlmProvider.requestCount

        assertEquals("Saved to your library.", say("Save this, please."))
        assertEquals("That's already in your library.", say("save that answer"))

        val saved = library.savedAnswers().first().single()
        assertEquals("Explain sparse attention", saved.title)
        assertTrue(saved.directAnswer!!.startsWith("Sparse attention models"))
        assertEquals(requests, fakeLlmProvider.requestCount)

        // The bookmark takes it out again.
        viewModel.toggleSaved(viewModel.messages.value.last())
        advanceUntilIdle()
        assertTrue(library.savedAnswers().first().isEmpty())
    }

    @Test
    fun savedAnswer_isReadAloud_andItsChatContinues() = runTest {
        say("Explain sparse attention")
        say("save this")
        val id = library.savedAnswers().first().single().id
        viewModel.endVoiceConversation()
        viewModel.startNewConversation()

        viewModel.begin(AskStart.ReadSaved(id))
        advanceUntilIdle()

        assertEquals(VoicePhase.SPEAKING, viewModel.uiState.value.voicePhase)
        assertTrue(viewModel.uiState.value.spokenAnswer.startsWith("Sparse attention models"))
        assertEquals("Explain sparse attention", viewModel.messages.value.first().content)
    }

    @Test
    fun savedAnswersAndTheLastChat_canBeOpenedByVoice() = runTest {
        assertTrue(say("read my saved answer").startsWith("You haven't saved any answers yet."))
        say("Explain sparse attention")
        say("save this")
        say("new chat")
        assertTrue(viewModel.messages.value.isEmpty())

        say("continue my last chat")
        assertEquals("Explain sparse attention", viewModel.messages.value.first().content)
        assertTrue(say("read my saved answer").startsWith("Sparse attention models"))
        assertEquals(1, fakeLlmProvider.requestCount)
    }

    @Test
    fun notes_areTakenFoundAndDeletedByVoice_andGivenToTheModel() = runTest {
        assertTrue(say("read my notes").startsWith("You don't have any notes yet."))
        assertEquals("Noted: Solid state batteries last longer.", say("take a note: solid state batteries last longer"))
        say("remember that I'm a nurse")
        say("remember that I'm a nurse")
        say("From now on, answer in simple words")
        assertEquals(3, library.notes().first().size)
        assertEquals(0, fakeLlmProvider.requestCount)

        say("Explain sparse attention")
        val instruction = fakeLlmProvider.lastRequest!!.systemInstruction!!
        assertTrue(instruction.contains("- I'm a nurse"))
        assertTrue(instruction.indexOf("- From now on") < instruction.indexOf("- I'm a nurse"))

        say("save this")
        assertEquals("You noted: Solid state batteries last longer.", say("what do I know about battery"))
        assertTrue(say("what do I know about sparse attention").contains("You saved this about Explain sparse attention."))
        assertEquals("You have no notes or saved answers about whales.", say("what do I know about whales"))

        assertEquals("I deleted this note: I'm a nurse.", say("forget that I'm a nurse"))
        assertEquals("I couldn't find a note about that.", say("forget about whales"))
        assertEquals(1, fakeLlmProvider.requestCount)
    }

    @Test
    fun clearingChatsByVoice_needsAYes() = runTest {
        say("Explain sparse attention")
        assertTrue(say("delete all my chats").contains("Say yes"))
        assertEquals("Okay, nothing was deleted.", say("no"))
        assertEquals(1, library.chats().first().size)

        // Anything other than a yes keeps the chats, and a later yes doesn't count.
        say("delete all my chats")
        say("new chat")
        assertEquals(1, library.chats().first().size)

        say("delete all my chats")
        assertEquals("All your chats were deleted.", say("yes, delete them"))
        assertTrue(library.chats().first().isEmpty())
    }

    @Test
    fun theVoice_canBeChangedByVoice() = runTest {
        advanceUntilIdle()
        say("speak faster")
        say("speak faster")
        say("speak in a deeper voice")
        assertEquals(1.5f, viewModel.settings.value!!.speechRate)
        assertEquals(0.75f, viewModel.settings.value!!.speechPitch)
        repeat(9) { say("speak slower") }
        assertEquals(0.5f, viewModel.settings.value!!.speechRate)

        say("remind me of my briefing every morning")
        assertTrue(viewModel.settings.value!!.isBriefingReminderOn)
        say("turn off briefing reminders")
        assertFalse(viewModel.settings.value!!.isBriefingReminderOn)
    }

    @Test
    fun bengaliAndHindi_areSpokenAndUnderstood() = runTest {
        advanceUntilIdle()
        assertEquals("ঠিক আছে, এখন থেকে বাংলায় কথা বলব।", say("speak Bengali"))
        assertTrue(say("কোয়ান্টাম কম্পিউটিং ফলো করো").startsWith("আপনি এখন কোয়ান্টাম কম্পিউটিং ফলো করছেন।".let(::nfc)))
        assertEquals(1, library.topics().first().size)

        say("আমার ব্রিফিং শোনাও")
        assertTrue(fakeLlmProvider.lastRequest!!.systemInstruction!!.contains("Write the whole answer in Bengali"))

        assertEquals("ठीक है, अब हम हिन्दी में बात करेंगे।", say("हिन्दी में बोलो"))
        assertEquals("आपकी लाइब्रेरी में सेव हो गया।", say("इसे सेव करो"))
        // A new language needs a new briefing.
        say("मेरी ब्रीफिंग सुनाओ")
        assertEquals(2, fakeLlmProvider.requestCount)
        assertEquals("Okay, let's speak English.", say("अंग्रेज़ी में बोलो"))
    }

    private fun nfc(text: String) = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFC)

    @Test
    fun reachingALimit_isSaidOutLoud_andTheConversationGoesOn() = runTest {
        advanceUntilIdle()
        fakeLlmProvider.error = AppError.AIError.RateLimited(message = "Try again in about 2 minutes.")
        assertTrue(say("why is the sky blue").startsWith("The AI models are at their limit"))
        assertEquals("Try again in about 2 minutes.", viewModel.uiState.value.errorMessage)
        viewModel.onAnswerSpoken()
        assertEquals(VoicePhase.LISTENING, viewModel.uiState.value.voicePhase)
    }

    @Test
    fun anAnswerFromMemory_saysSo() = runTest {
        advanceUntilIdle()
        fakeLlmProvider.isFromMemory = true
        assertTrue(say("why is the sky blue").startsWith("I can't search the web right now"))
    }

    @Test
    fun topics_canBeFollowedAndUnfollowedByVoice() = runTest {
        assertTrue(say("What topics do I follow?").startsWith("You aren't following any topics yet."))
        say("Follow quantum computing")
        say("follow Quantum Computing")
        say("follow gene editing")
        assertEquals(2, library.topics().first().size)

        assertEquals("You're no longer following gene editing.", say("Stop following gene editing"))
        assertEquals("You weren't following gene editing.", say("unfollow gene editing"))
        assertEquals("You follow quantum computing.", say("what topics do I follow"))
        assertEquals(0, fakeLlmProvider.requestCount)
    }

    @Test
    fun briefing_asksGeminiOnceADay_untilTheTopicsChange() = runTest {
        assertTrue(say("Play my briefing").startsWith("You aren't following any topics yet."))
        say("follow quantum computing")

        assertTrue(say("play my briefing").startsWith("Sparse attention models"))
        assertTrue(fakeLlmProvider.lastRequest!!.prompt.contains("quantum computing"))
        assertEquals("Daily briefing", library.chats().first().single().title)
        assertEquals(1, fakeLlmProvider.requestCount)

        viewModel.endVoiceConversation()
        viewModel.begin(AskStart.PlayBriefing)
        advanceUntilIdle()
        assertEquals(VoicePhase.SPEAKING, viewModel.uiState.value.voicePhase)
        assertEquals(1, fakeLlmProvider.requestCount)

        say("follow gene editing")
        say("play my briefing")
        assertEquals(2, fakeLlmProvider.requestCount)
    }

    @Test
    fun goodbye_endsTheConversation() = runTest {
        say("goodbye")
        assertEquals(VoicePhase.OFF, viewModel.uiState.value.voicePhase)
    }

    @Test
    fun clearingChats_emptiesTheOpenChat_andKeepsSavedAnswers() = runTest {
        say("Explain sparse attention")
        say("save this")
        library.clearChats()
        advanceUntilIdle()

        assertTrue(viewModel.messages.value.isEmpty())
        assertTrue(library.chats().first().isEmpty())
        assertEquals(1, library.savedAnswers().first().size)
    }

    @Test
    fun export_containsTopicsAnswersAndChats() = runTest {
        say("follow quantum computing")
        say("Explain sparse attention")
        say("save this")
        val text = library.export()

        assertTrue(text.contains("- quantum computing"))
        assertTrue(text.contains("SAVED ANSWERS (1)"))
        assertTrue(text.contains("You: Explain sparse attention"))
    }
}

class FakeSavedResearchDao : SavedResearchDao {
    private val items = MutableStateFlow<List<SavedResearchEntity>>(emptyList())

    override fun getSavedResearch(userId: String) = items.map { all -> all.filter { it.userId == userId }.sortedByDescending { it.savedAt } }
    override suspend fun upsertSavedResearch(item: SavedResearchEntity) = upsertSavedResearchList(listOf(item))
    override suspend fun upsertSavedResearchList(items: List<SavedResearchEntity>) {
        val ids = items.map { it.id }
        this.items.value = this.items.value.filter { it.id !in ids } + items
    }
    override suspend fun deleteSavedResearch(id: String, userId: String) {
        items.value = items.value.filterNot { it.id == id && it.userId == userId }
    }
    override suspend fun getUnsyncedSavedResearch(userId: String) = items.value.filter { !it.isSynced }
    override suspend fun markSynced(id: String, userId: String) = Unit
    override suspend fun updateSyncStatus(id: String, userId: String, status: String) = Unit
    override suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>) = Unit
    override suspend fun clearUserSavedResearch(userId: String) {
        items.value = items.value.filter { it.userId != userId }
    }
}

class FakeDataStore : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(data.value).also { data.value = it }
}

class FakeUserNoteDao : UserNoteDao {
    private val items = MutableStateFlow<List<UserNoteEntity>>(emptyList())

    override fun getUserNotes(userId: String) = items.map { all -> all.filter { it.userId == userId }.reversed() }
    override suspend fun upsertNote(note: UserNoteEntity) = upsertNotes(listOf(note))
    override suspend fun upsertNotes(notes: List<UserNoteEntity>) {
        items.value = items.value.filter { old -> notes.none { it.id == old.id } } + notes
    }
    override suspend fun deleteNote(id: String, userId: String) {
        items.value = items.value.filterNot { it.id == id && it.userId == userId }
    }
    override suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>) = Unit
    override suspend fun clearUserNotes(userId: String) {
        items.value = items.value.filter { it.userId != userId }
    }
    override suspend fun getUnsyncedNotes(userId: String) = items.value.filter { !it.isSynced }
    override suspend fun markSynced(id: String, userId: String) = Unit
}

class FakeFollowedTopicDao : FollowedTopicDao {
    private val items = MutableStateFlow<List<FollowedTopicEntity>>(emptyList())

    override fun getFollowedTopics(userId: String) = items.map { all -> all.filter { it.userId == userId } }
    override suspend fun followTopic(topic: FollowedTopicEntity) = upsertFollowedTopics(listOf(topic))
    override suspend fun upsertFollowedTopics(topics: List<FollowedTopicEntity>) {
        val ids = topics.map { it.topicId }
        items.value = items.value.filter { it.topicId !in ids } + topics
    }
    override suspend fun unfollowTopic(userId: String, topicId: String) {
        items.value = items.value.filterNot { it.topicId == topicId && it.userId == userId }
    }
    override suspend fun isTopicFollowed(userId: String, topicId: String) =
        items.value.any { it.topicId == topicId && it.userId == userId }
    override suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>) = Unit
    override suspend fun clearUserFollowedTopics(userId: String) {
        items.value = items.value.filter { it.userId != userId }
    }
    override suspend fun getUnsyncedFollowedTopics(userId: String) = items.value.filter { !it.isSynced }
    override suspend fun markSynced(userId: String, topicId: String) = Unit
}

class FakeConversationDao : ConversationDao {
    private val conversations = MutableStateFlow<Map<String, ConversationEntity>>(emptyMap())

    override fun getConversations(userId: String): Flow<List<ConversationEntity>> {
        return conversations.map { map ->
            map.values.filter { it.userId == userId }.sortedByDescending { it.updatedAt }
        }
    }

    override fun getConversationById(id: String, userId: String): Flow<ConversationEntity?> {
        return conversations.map { map -> map[id]?.takeIf { it.userId == userId } }
    }

    override suspend fun getConversationByIdOnce(id: String, userId: String): ConversationEntity? {
        return conversations.value[id]?.takeIf { it.userId == userId }
    }

    override suspend fun upsertConversation(conversation: ConversationEntity) {
        conversations.value = conversations.value + (conversation.id to conversation)
    }

    override suspend fun upsertConversations(conversations: List<ConversationEntity>) {
        this.conversations.value = this.conversations.value + conversations.associateBy { it.id }
    }

    override suspend fun deleteConversation(id: String, userId: String) {
        if (conversations.value[id]?.userId == userId) {
            conversations.value = conversations.value - id
        }
    }

    override suspend fun updateSaveStatus(id: String, userId: String, isSaved: Boolean) {
        val current = conversations.value[id]?.takeIf { it.userId == userId } ?: return
        conversations.value = conversations.value + (id to current.copy(isSaved = isSaved))
    }

    override suspend fun getUnsyncedConversations(userId: String): List<ConversationEntity> {
        return conversations.value.values.filter { it.userId == userId && !it.isSynced }
    }

    override suspend fun markSynced(id: String, userId: String, updatedAt: Long) {
        val current = conversations.value[id]?.takeIf { it.userId == userId } ?: return
        conversations.value = conversations.value + (id to current.copy(isSynced = true, syncStatus = "SYNCED"))
    }

    override suspend fun updateSyncStatus(id: String, userId: String, status: String) {
        val current = conversations.value[id]?.takeIf { it.userId == userId } ?: return
        conversations.value = conversations.value + (id to current.copy(syncStatus = status))
    }

    override suspend fun clearUserConversations(userId: String) {
        conversations.value = conversations.value.filterValues { it.userId != userId }
    }
}

class FakeChatMessageDao : ChatMessageDao {
    override suspend fun getMessageOnce(id: String, userId: String): ChatMessageEntity? =
        messages.value[id]?.takeIf { it.userId == userId }

    private val messages = MutableStateFlow<Map<String, ChatMessageEntity>>(emptyMap())

    override fun getMessagesForConversation(conversationId: String, userId: String): Flow<List<ChatMessageEntity>> {
        return messages.map { map ->
            map.values.filter { it.conversationId == conversationId && it.userId == userId }.sortedBy { it.timestamp }
        }
    }

    override suspend fun upsertMessage(message: ChatMessageEntity) {
        messages.value = messages.value + (message.id to message)
    }

    override suspend fun upsertMessages(messages: List<ChatMessageEntity>) {
        this.messages.value = this.messages.value + messages.associateBy { it.id }
    }

    override suspend fun deleteMessage(id: String, userId: String) {
        if (messages.value[id]?.userId == userId) {
            messages.value = messages.value - id
        }
    }

    override suspend fun deleteMessagesForConversation(conversationId: String, userId: String) {
        messages.value = messages.value.filterValues { !(it.conversationId == conversationId && it.userId == userId) }
    }

    override suspend fun getUnsyncedMessages(userId: String): List<ChatMessageEntity> {
        return messages.value.values.filter { it.userId == userId && !it.isSynced }
    }

    override suspend fun markSynced(id: String, userId: String) {
        val current = messages.value[id]?.takeIf { it.userId == userId } ?: return
        messages.value = messages.value + (id to current.copy(isSynced = true, syncStatus = "SYNCED"))
    }

    override suspend fun updateSyncStatus(id: String, userId: String, status: String) {
        val current = messages.value[id]?.takeIf { it.userId == userId } ?: return
        messages.value = messages.value + (id to current.copy(syncStatus = status))
    }

    override suspend fun clearUserMessages(userId: String) {
        messages.value = messages.value.filterValues { it.userId != userId }
    }
}

class FakeAuthRepository : AuthRepository {
    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    override val authState: StateFlow<AuthState> = _authState

    private var currentUser: AuthUser? = null

    override fun getCurrentUserId(): String? = currentUser?.id

    override fun getCurrentUser(): AuthUser? = currentUser

    override fun isAuthenticated(): Boolean = currentUser != null

    override suspend fun signInWithEmail(email: String, password: String): Result<AuthUser> {
        val user = AuthUser(id = "user-123", email = email, displayName = "Researcher")
        currentUser = user
        _authState.value = AuthState.Authenticated(user)
        return Result.success(user)
    }

    override suspend fun signUpWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<AuthUser> {
        val user = AuthUser(id = "user-new", email = email, displayName = displayName)
        currentUser = user
        _authState.value = AuthState.Authenticated(user)
        return Result.success(user)
    }

    override suspend fun signInAnonymously(): Result<AuthUser> {
        val guest = AuthUser(id = "guest-123", email = null, displayName = "Guest Researcher", isAnonymous = true)
        currentUser = guest
        _authState.value = AuthState.Anonymous(guest)
        return Result.success(guest)
    }

    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> {
        val googleUser = AuthUser(id = "google-123", email = "google@knowra.ai", displayName = "Google User")
        currentUser = googleUser
        _authState.value = AuthState.Authenticated(googleUser)
        return Result.success(googleUser)
    }

    override suspend fun linkAnonymousAccountWithEmail(email: String, password: String): Result<AuthUser> {
        val linked = AuthUser(id = "guest-123", email = email, displayName = "Linked User", isAnonymous = false)
        currentUser = linked
        _authState.value = AuthState.Authenticated(linked)
        return Result.success(linked)
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> {
        return Result.success(Unit)
    }

    override suspend fun signOut(): Result<Unit> {
        currentUser = null
        _authState.value = AuthState.Unauthenticated
        return Result.success(Unit)
    }

    override suspend fun deleteAccount(passwordForReauth: String?): Result<Unit> {
        signOut()
        return Result.success(Unit)
    }

    override suspend fun getIdToken(forceRefresh: Boolean): Result<String> {
        return Result.success("mock-firebase-id-token")
    }
}

class FakeLLMProvider : LLMProvider {
    override val providerId: String = "fake-provider"
    override val providerName: String = "Fake LLM Provider for Testing"

    var requestCount = 0
        private set
    var lastRequest: AIRequest? = null
        set(value) {
            field = value
            requestCount++
        }
    var stopsHalfway = false
    var error: AppError? = null
    var isFromMemory = false

    var responseText: String = """
        ## Direct Answer
        Sparse attention models reduce complexity from O(N^2) to O(N sqrt(N)).
        
        ## Detailed Explanation
        By attending only to a subset of tokens through sliding windows or block patterns.
        
        ### Key Findings
        - Reduces GPU memory bandwidth pressure.
    """.trimIndent()

    override suspend fun checkAvailability(): ProviderStatus = ProviderStatus.Ready(listOf("test-model"))

    override suspend fun generateContent(request: AIRequest): Result<String> {
        return Result.success(responseText)
    }

    override fun generateContentStream(request: AIRequest): Flow<AIResponseChunk> = flow {
        lastRequest = request
        error?.let { throw AIException(it) }
        emit(AIResponseChunk(text = responseText, tokenUsage = TokenUsage(promptTokens = 20, candidateTokens = 10)))
        if (stopsHalfway) awaitCancellation()
        emit(
            AIResponseChunk(
                text = "",
                isComplete = true,
                tokenUsage = TokenUsage(promptTokens = 20, candidateTokens = 50),
                isFromMemory = isFromMemory,
                grounding = if (isFromMemory) null else SearchGrounding(
                    listOf(
                        GroundedClaim(
                            "Sparse attention models reduce complexity from O(N^2) to O(N sqrt(N)).",
                            listOf(
                                WebSource("nature.com", "https://example.com/1"),
                                WebSource("arxiv.org", "https://example.com/2")
                            )
                        )
                    )
                )
            )
        )
    }

    override suspend fun countTokens(request: AIRequest): Result<Int> {
        return Result.success(50)
    }

    override suspend fun analyzeImageResearch(
        prompt: String,
        imageBytes: ByteArray,
        mimeType: String
    ): Result<String> {
        return Result.success("Analyzed image: $prompt")
    }
}
