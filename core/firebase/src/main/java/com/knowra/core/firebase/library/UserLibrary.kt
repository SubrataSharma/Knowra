package com.knowra.core.firebase.library

import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.common.auth.AuthRepository
import com.knowra.core.common.model.DailyBriefing
import com.knowra.core.database.dao.ChatMessageDao
import com.knowra.core.database.dao.ConversationDao
import com.knowra.core.database.dao.FollowedTopicDao
import com.knowra.core.database.dao.SavedResearchDao
import com.knowra.core.database.dao.UserNoteDao
import com.knowra.core.database.entity.ChatMessageEntity
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.database.entity.FollowedTopicEntity
import com.knowra.core.database.entity.SavedResearchEntity
import com.knowra.core.database.entity.UserNoteEntity
import com.knowra.core.datastore.PreferencesDataStore
import com.knowra.core.firebase.firestore.FirestoreSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * What the signed-in person keeps: notes, saved answers, followed topics and chats. Stored on the phone and in
 * Firebase. Google's terms allow keeping answers in a chat history or when the person saves them, but not
 * collecting them automatically or learning from them. So only the person's own notes are given to the model.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class UserLibrary @Inject constructor(
    private val savedResearchDao: SavedResearchDao,
    private val followedTopicDao: FollowedTopicDao,
    private val conversationDao: ConversationDao,
    private val chatMessageDao: ChatMessageDao,
    private val userNoteDao: UserNoteDao,
    private val authRepository: AuthRepository,
    private val preferences: PreferencesDataStore,
    private val sync: FirestoreSyncManager? = null
) {
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Follows the login, so nobody sees the library of whoever used the phone before. */
    private fun <T> forUser(signedOut: T, content: (userId: String) -> Flow<T>): Flow<T> =
        authRepository.authState
            .map { authRepository.getCurrentUserId() }
            .distinctUntilChanged()
            .flatMapLatest { userId -> if (userId == null) flowOf(signedOut) else content(userId) }

    // Saved answers

    fun savedAnswers(): Flow<List<SavedResearchEntity>> = forUser(emptyList()) { userId ->
        syncScope.launch { sync?.syncSavedResearch(userId) }
        savedResearchDao.getSavedResearch(userId)
    }

    /** [id] is the answer's message id, so an answer can't be saved twice. */
    suspend fun saveAnswer(
        id: String,
        question: String,
        answer: String,
        details: String,
        sources: String,
        evidenceStatus: String
    ) {
        val userId = authRepository.getCurrentUserId() ?: return
        savedResearchDao.upsertSavedResearch(
            SavedResearchEntity(
                id = id,
                userId = userId,
                title = question,
                summary = answer,
                topicName = "",
                savedAt = System.currentTimeMillis(),
                evidenceStatus = evidenceStatus,
                directAnswer = answer,
                detailedExplanation = details,
                citationsJson = sources,
                isSynced = false,
                syncStatus = "PENDING"
            )
        )
        syncScope.launch { sync?.syncSavedResearch(userId) }
    }

    suspend fun removeAnswer(id: String) {
        val userId = authRepository.getCurrentUserId() ?: return
        sync?.deleteSavedResearchRemote(id, userId)
        savedResearchDao.deleteSavedResearch(id, userId)
    }

    /** The chat a saved answer came from, or null if that chat was deleted. */
    suspend fun chatOfAnswer(id: String): String? {
        val userId = authRepository.getCurrentUserId() ?: return null
        return chatMessageDao.getMessageOnce(id, userId)?.conversationId
    }

    // Notes

    fun notes(): Flow<List<UserNoteEntity>> = forUser(emptyList()) { userId ->
        syncScope.launch { sync?.syncUserNotes(userId) }
        userNoteDao.getUserNotes(userId)
    }

    /** Returns false if [text] is empty. The same note isn't added twice. */
    suspend fun addNote(text: String): Boolean {
        val userId = authRepository.getCurrentUserId() ?: return false
        val content = text.trim().take(MAX_NOTE_LENGTH)
        if (content.isEmpty()) return false
        if (userNoteDao.getUserNotes(userId).first().any { it.content.equals(content, ignoreCase = true) }) return true
        val now = System.currentTimeMillis()
        userNoteDao.upsertNote(
            UserNoteEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                title = "",
                content = content,
                createdAt = now,
                updatedAt = now,
                isSynced = false,
                syncStatus = "PENDING"
            )
        )
        syncScope.launch { sync?.syncUserNotes(userId) }
        return true
    }

    suspend fun deleteNote(id: String) {
        val userId = authRepository.getCurrentUserId() ?: return
        sync?.deleteNoteRemote(id, userId)
        userNoteDao.deleteNote(id, userId)
    }

    suspend fun findNotes(query: String): List<UserNoteEntity> = LibrarySearch.find(query, notes().first()) { it.content }

    suspend fun findSavedAnswers(query: String): List<SavedResearchEntity> =
        LibrarySearch.find(query, savedAnswers().first()) { "${it.title} ${it.summary} ${it.detailedExplanation.orEmpty()}" }

    /** Notes to give to the model with [question]: how to answer first, then the ones about its subject. */
    suspend fun notesFor(question: String): List<String> {
        val userId = authRepository.getCurrentUserId() ?: return emptyList()
        val notes = userNoteDao.getUserNotes(userId).first().map { it.content }
        return LibrarySearch.rank(question, notes) { it }
            .sortedByDescending { HOW_TO_ANSWER.any { start -> it.startsWith(start, ignoreCase = true) } }
            .take(MAX_NOTES_PER_QUESTION)
    }

    // Topics

    fun topics(): Flow<List<FollowedTopicEntity>> = forUser(emptyList()) { userId ->
        syncScope.launch { sync?.syncFollowedTopics(userId) }
        followedTopicDao.getFollowedTopics(userId)
    }

    /** Returns false if [name] has no letters or digits. */
    suspend fun follow(name: String): Boolean {
        val userId = authRepository.getCurrentUserId() ?: return false
        val topicId = topicId(name)
        if (topicId.isEmpty()) return false
        if (!followedTopicDao.isTopicFollowed(userId, topicId)) {
            followedTopicDao.followTopic(
                FollowedTopicEntity(
                    userId = userId,
                    topicId = topicId,
                    topicName = name.trim().take(MAX_TOPIC_LENGTH),
                    followedAt = System.currentTimeMillis(),
                    isSynced = false,
                    syncStatus = "PENDING"
                )
            )
            syncScope.launch { sync?.syncFollowedTopics(userId) }
        }
        return true
    }

    /** Returns false if the topic wasn't followed. */
    suspend fun unfollow(name: String): Boolean {
        val userId = authRepository.getCurrentUserId() ?: return false
        val topicId = topicId(name)
        if (!followedTopicDao.isTopicFollowed(userId, topicId)) return false
        sync?.unfollowTopicRemote(topicId, userId)
        followedTopicDao.unfollowTopic(userId, topicId)
        return true
    }

    // Daily briefing

    /** The briefing for the topics followed now, or null if it hasn't been made yet. */
    fun briefing(day: LocalDate): Flow<ChatMessageEntity?> = forUser(null) { userId ->
        combine(
            followedTopicDao.getFollowedTopics(userId),
            preferences.userPreferences.map { it.voiceLanguage }
        ) { topics, language ->
            DailyBriefing.conversationId(userId, day, topics.map { it.topicId }, language)
        }.distinctUntilChanged().flatMapLatest { id ->
            chatMessageDao.getMessagesForConversation(id, userId).map { messages ->
                messages.lastOrNull { it.role == "ASSISTANT" && it.messageStatus == "COMPLETED" }
            }
        }
    }

    suspend fun briefingId(day: LocalDate, topics: List<FollowedTopicEntity>): String = DailyBriefing.conversationId(
        userId = authRepository.getCurrentUserId().orEmpty(),
        day = day,
        topicIds = topics.map { it.topicId },
        language = preferences.userPreferences.first().voiceLanguage
    )

    // Chats

    fun chats(): Flow<List<ConversationEntity>> = forUser(emptyList()) { userId ->
        syncScope.launch { sync?.syncConversations(userId) }
        conversationDao.getConversations(userId)
    }

    /** Deletes every chat from the account and then from this phone. Saved answers and topics stay. */
    suspend fun clearChats(): Result<Unit> {
        val userId = authRepository.getCurrentUserId()
            ?: return Result.failure(AppError.AuthError.Unauthenticated("User is not authenticated."))
        val remote = sync?.deleteAllConversationsRemote(userId)
        if (remote is Result.Failure) return remote
        chatMessageDao.clearUserMessages(userId)
        conversationDao.clearUserConversations(userId)
        return Result.success(Unit)
    }

    /** Everything in the library as text that can be read anywhere. */
    suspend fun export(): String {
        val userId = authRepository.getCurrentUserId() ?: return ""
        val chats = conversationDao.getConversations(userId).first()
        return libraryAsText(
            notes = userNoteDao.getUserNotes(userId).first(),
            topics = followedTopicDao.getFollowedTopics(userId).first(),
            savedAnswers = savedResearchDao.getSavedResearch(userId).first(),
            chats = chats.map { it to chatMessageDao.getMessagesForConversation(it.id, userId).first() }
        )
    }

    companion object {
        /** Notes that start like this say how Knowra should answer. The others are Bengali and Hindi. */
        private val HOW_TO_ANSWER = listOf("From now on", "এখন থেকে", "अब से")

        private const val MAX_TOPIC_LENGTH = 80
        private const val MAX_NOTE_LENGTH = 1000
        private const val MAX_NOTES_PER_QUESTION = 20

        /** The same topic gets the same id however it is written, and the id is safe as a Firestore name. */
        fun topicId(name: String): String = name.trim().take(MAX_TOPIC_LENGTH).lowercase(Locale.ROOT)
            .replace(Regex("""[^\p{L}\p{M}\p{N}+#]+"""), "-").trim('-')
    }
}
