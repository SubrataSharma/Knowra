package com.knowra.core.firebase

import android.content.ContextWrapper
import com.knowra.core.common.Result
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
import com.knowra.core.firebase.firestore.FirestoreSyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FirestoreSyncManagerTest {

    private lateinit var syncManager: FirestoreSyncManager
    private val fakeConversationDao = TestConversationDao()
    private val fakeChatMessageDao = TestChatMessageDao()
    private val fakeSavedResearchDao = TestSavedResearchDao()
    private val fakeUserNoteDao = TestUserNoteDao()
    private val fakeFollowedTopicDao = TestFollowedTopicDao()

    @Before
    fun setUp() {
        val mockContext = object : ContextWrapper(null) {}
        syncManager = FirestoreSyncManager(
            conversationDao = fakeConversationDao,
            chatMessageDao = fakeChatMessageDao,
            savedResearchDao = fakeSavedResearchDao,
            userNoteDao = fakeUserNoteDao,
            followedTopicDao = fakeFollowedTopicDao,
            context = mockContext
        )
    }

    @Test
    fun syncAll_whenFirebaseNotInitialized_returnsSuccessWithoutCrashing() = runTest {
        val result = syncManager.syncAll("user-123")
        assertTrue(result is Result.Success)
    }

    @Test
    fun syncConversations_offline_doesNotCrash() = runTest {
        val result = syncManager.syncConversations("user-123")
        assertTrue(result is Result.Success)
    }

    @Test
    fun syncMessages_offline_doesNotCrash() = runTest {
        val result = syncManager.syncMessages("conv-1", "user-123")
        assertTrue(result is Result.Success)
    }
}

private class TestConversationDao : ConversationDao {
    private val conversations = MutableStateFlow<Map<String, ConversationEntity>>(emptyMap())

    override fun getConversations(userId: String): Flow<List<ConversationEntity>> =
        conversations.map { map -> map.values.filter { it.userId == userId } }

    override fun getConversationById(id: String, userId: String): Flow<ConversationEntity?> =
        conversations.map { map -> map[id]?.takeIf { it.userId == userId } }

    override suspend fun getConversationByIdOnce(id: String, userId: String): ConversationEntity? =
        conversations.value[id]?.takeIf { it.userId == userId }

    override suspend fun upsertConversation(conversation: ConversationEntity) {
        conversations.value = conversations.value + (conversation.id to conversation)
    }

    override suspend fun upsertConversations(conversations: List<ConversationEntity>) {
        this.conversations.value = this.conversations.value + conversations.associateBy { it.id }
    }

    override suspend fun deleteConversation(id: String, userId: String) {
        conversations.value = conversations.value.filterKeys { it != id }
    }

    override suspend fun updateSaveStatus(id: String, userId: String, isSaved: Boolean) {}

    override suspend fun getUnsyncedConversations(userId: String): List<ConversationEntity> =
        conversations.value.values.filter { it.userId == userId && !it.isSynced }

    override suspend fun markSynced(id: String, userId: String, updatedAt: Long) {
        val current = conversations.value[id] ?: return
        conversations.value = conversations.value + (id to current.copy(isSynced = true, syncStatus = "SYNCED"))
    }

    override suspend fun updateSyncStatus(id: String, userId: String, status: String) {}

    override suspend fun clearUserConversations(userId: String) {
        conversations.value = conversations.value.filterValues { it.userId != userId }
    }
}

private class TestChatMessageDao : ChatMessageDao {
    override suspend fun getMessageOnce(id: String, userId: String): ChatMessageEntity? = null
    private val messages = MutableStateFlow<Map<String, ChatMessageEntity>>(emptyMap())

    override fun getMessagesForConversation(conversationId: String, userId: String): Flow<List<ChatMessageEntity>> =
        messages.map { map -> map.values.filter { it.conversationId == conversationId && it.userId == userId } }

    override suspend fun upsertMessage(message: ChatMessageEntity) {
        messages.value = messages.value + (message.id to message)
    }

    override suspend fun upsertMessages(messages: List<ChatMessageEntity>) {
        this.messages.value = this.messages.value + messages.associateBy { it.id }
    }

    override suspend fun deleteMessage(id: String, userId: String) {
        messages.value = messages.value.filterKeys { it != id }
    }

    override suspend fun deleteMessagesForConversation(conversationId: String, userId: String) {
        messages.value = messages.value.filterValues { !(it.conversationId == conversationId && it.userId == userId) }
    }

    override suspend fun getUnsyncedMessages(userId: String): List<ChatMessageEntity> =
        messages.value.values.filter { it.userId == userId && !it.isSynced }

    override suspend fun markSynced(id: String, userId: String) {
        val current = messages.value[id] ?: return
        messages.value = messages.value + (id to current.copy(isSynced = true, syncStatus = "SYNCED"))
    }

    override suspend fun updateSyncStatus(id: String, userId: String, status: String) {}

    override suspend fun clearUserMessages(userId: String) {
        messages.value = messages.value.filterValues { it.userId != userId }
    }
}

private class TestSavedResearchDao : SavedResearchDao {
    override suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>) = Unit
    private val items = MutableStateFlow<Map<String, SavedResearchEntity>>(emptyMap())

    override fun getSavedResearch(userId: String): Flow<List<SavedResearchEntity>> =
        items.map { it.values.filter { item -> item.userId == userId } }

    override suspend fun upsertSavedResearch(item: SavedResearchEntity) {
        items.value = items.value + (item.id to item)
    }

    override suspend fun upsertSavedResearchList(items: List<SavedResearchEntity>) {
        this.items.value = this.items.value + items.associateBy { it.id }
    }

    override suspend fun deleteSavedResearch(id: String, userId: String) {
        items.value = items.value.filterKeys { it != id }
    }

    override suspend fun clearUserSavedResearch(userId: String) {
        items.value = items.value.filterValues { it.userId != userId }
    }

    override suspend fun getUnsyncedSavedResearch(userId: String): List<SavedResearchEntity> =
        items.value.values.filter { it.userId == userId && !it.isSynced }

    override suspend fun markSynced(id: String, userId: String) {
        val current = items.value[id] ?: return
        items.value = items.value + (id to current.copy(isSynced = true, syncStatus = "SYNCED"))
    }

    override suspend fun updateSyncStatus(id: String, userId: String, status: String) {
        val current = items.value[id] ?: return
        items.value = items.value + (id to current.copy(syncStatus = status))
    }
}

private class TestUserNoteDao : UserNoteDao {
    override suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>) = Unit
    private val notes = MutableStateFlow<Map<String, UserNoteEntity>>(emptyMap())

    override fun getUserNotes(userId: String): Flow<List<UserNoteEntity>> =
        notes.map { it.values.filter { note -> note.userId == userId } }

    override suspend fun upsertNote(note: UserNoteEntity) {
        notes.value = notes.value + (note.id to note)
    }

    override suspend fun upsertNotes(notes: List<UserNoteEntity>) {
        this.notes.value = this.notes.value + notes.associateBy { it.id }
    }

    override suspend fun deleteNote(id: String, userId: String) {
        notes.value = notes.value.filterKeys { it != id }
    }

    override suspend fun clearUserNotes(userId: String) {
        notes.value = notes.value.filterValues { it.userId != userId }
    }

    override suspend fun getUnsyncedNotes(userId: String): List<UserNoteEntity> =
        notes.value.values.filter { it.userId == userId && !it.isSynced }

    override suspend fun markSynced(id: String, userId: String) {
        val current = notes.value[id] ?: return
        notes.value = notes.value + (id to current.copy(isSynced = true, syncStatus = "SYNCED"))
    }
}

private class TestFollowedTopicDao : FollowedTopicDao {
    override suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>) = Unit
    private val topics = MutableStateFlow<Map<String, FollowedTopicEntity>>(emptyMap())

    override fun getFollowedTopics(userId: String): Flow<List<FollowedTopicEntity>> =
        topics.map { it.values.filter { topic -> topic.userId == userId } }

    override suspend fun followTopic(topic: FollowedTopicEntity) {
        topics.value = topics.value + (topic.topicId to topic)
    }

    override suspend fun upsertFollowedTopics(topics: List<FollowedTopicEntity>) {
        this.topics.value = this.topics.value + topics.associateBy { it.topicId }
    }

    override suspend fun unfollowTopic(userId: String, topicId: String) {
        topics.value = topics.value.filterKeys { it != topicId }
    }

    override suspend fun isTopicFollowed(userId: String, topicId: String): Boolean =
        topics.value[topicId]?.userId == userId

    override suspend fun clearUserFollowedTopics(userId: String) {
        topics.value = topics.value.filterValues { it.userId != userId }
    }

    override suspend fun getUnsyncedFollowedTopics(userId: String): List<FollowedTopicEntity> =
        topics.value.values.filter { it.userId == userId && !it.isSynced }

    override suspend fun markSynced(userId: String, topicId: String) {
        val current = topics.value[topicId] ?: return
        topics.value = topics.value + (topicId to current.copy(isSynced = true, syncStatus = "SYNCED"))
    }
}
