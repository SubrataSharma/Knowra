package com.knowra.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.knowra.core.database.dao.ChatMessageDao
import com.knowra.core.database.dao.ConversationDao
import com.knowra.core.database.dao.SavedResearchDao
import com.knowra.core.database.entity.ChatMessageEntity
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.database.entity.DevelopmentEntity
import com.knowra.core.database.entity.DomainPackEntity
import com.knowra.core.database.entity.SavedResearchEntity
import com.knowra.core.database.entity.TopicEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RoomDataIsolationTest {

    private lateinit var database: KnowraDatabase
    private lateinit var conversationDao: ConversationDao
    private lateinit var chatMessageDao: ChatMessageDao
    private lateinit var savedResearchDao: SavedResearchDao

    private val userA = "user-alice-101"
    private val userB = "user-bob-202"

    @Before
    fun initDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, KnowraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        conversationDao = database.conversationDao()
        chatMessageDao = database.chatMessageDao()
        savedResearchDao = database.savedResearchDao()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun userDataIsolation_preventsCrossAccountAccess() = runBlocking {
        conversationDao.upsertConversation(
            ConversationEntity(
                id = "conv-a-1",
                userId = userA,
                title = "Alice's Quantum Research",
                createdAt = 1000L,
                updatedAt = 1000L
            )
        )

        conversationDao.upsertConversation(
            ConversationEntity(
                id = "conv-b-1",
                userId = userB,
                title = "Bob's State Space Models",
                createdAt = 2000L,
                updatedAt = 2000L
            )
        )

        val aliceConversations = conversationDao.getConversations(userA).first()
        assertEquals(1, aliceConversations.size)
        assertEquals("Alice's Quantum Research", aliceConversations[0].title)

        val bobConversations = conversationDao.getConversations(userB).first()
        assertEquals(1, bobConversations.size)
        assertEquals("Bob's State Space Models", bobConversations[0].title)
    }

    @Test
    fun messageIsolation_cannotBeQueriedWithoutOwningUserId() = runBlocking {
        conversationDao.upsertConversation(
            ConversationEntity(
                id = "conv-a-secret",
                userId = userA,
                title = "Classified Inference",
                createdAt = 1000L,
                updatedAt = 1000L
            )
        )

        chatMessageDao.upsertMessage(
            ChatMessageEntity(
                id = "msg-a-1",
                conversationId = "conv-a-secret",
                userId = userA,
                role = "USER",
                content = "Top secret reasoning chain",
                timestamp = 1000L
            )
        )

        val aliceMessages = chatMessageDao.getMessagesForConversation("conv-a-secret", userA).first()
        assertEquals(1, aliceMessages.size)
        assertEquals("Top secret reasoning chain", aliceMessages[0].content)

        val bobMessages = chatMessageDao.getMessagesForConversation("conv-a-secret", userB).first()
        assertTrue(bobMessages.isEmpty())
    }

    @Test
    fun cascadingDeletion_removesChildMessagesWhenConversationDeleted() = runBlocking {
        conversationDao.upsertConversation(
            ConversationEntity(
                id = "conv-cascade",
                userId = userA,
                title = "Cascade Test",
                createdAt = 1000L,
                updatedAt = 1000L
            )
        )

        chatMessageDao.upsertMessage(
            ChatMessageEntity(
                id = "msg-1",
                conversationId = "conv-cascade",
                userId = userA,
                role = "USER",
                content = "Message 1",
                timestamp = 1000L
            )
        )
        chatMessageDao.upsertMessage(
            ChatMessageEntity(
                id = "msg-2",
                conversationId = "conv-cascade",
                userId = userA,
                role = "ASSISTANT",
                content = "Message 2",
                timestamp = 1001L
            )
        )

        val initialMessages = chatMessageDao.getMessagesForConversation("conv-cascade", userA).first()
        assertEquals(2, initialMessages.size)

        conversationDao.deleteConversation("conv-cascade", userA)

        val conv = conversationDao.getConversationByIdOnce("conv-cascade", userA)
        assertNull(conv)

        val remainingMessages = chatMessageDao.getMessagesForConversation("conv-cascade", userA).first()
        assertTrue(remainingMessages.isEmpty())
    }

    @Test
    fun upsertingExistingConversation_keepsItsMessages() = runBlocking {
        val conversation = ConversationEntity(
            id = "conv-upsert",
            userId = userA,
            title = "Original",
            createdAt = 1000L,
            updatedAt = 1000L
        )
        conversationDao.upsertConversation(conversation)
        chatMessageDao.upsertMessage(
            ChatMessageEntity(
                id = "msg-upsert",
                conversationId = "conv-upsert",
                userId = userA,
                role = "USER",
                content = "Not uploaded yet",
                timestamp = 1000L
            )
        )

        conversationDao.upsertConversation(conversation.copy(title = "Renamed"))
        conversationDao.upsertConversations(listOf(conversation.copy(title = "Synced")))

        assertEquals("Synced", conversationDao.getConversationByIdOnce("conv-upsert", userA)?.title)
        assertEquals(1, chatMessageDao.getMessagesForConversation("conv-upsert", userA).first().size)
    }

    @Test
    fun upsertingExistingPackAndTopic_keepsDevelopments() = runBlocking {
        val dao = database.knowledgeBaseDao()
        val pack = DomainPackEntity("pack", "Pack", "", "AI", isCurated = true)
        val topic = TopicEntity("topic", "pack", "Topic", "")
        dao.upsertDomainPacks(listOf(pack))
        dao.upsertTopics(listOf(topic))
        dao.upsertDevelopments(listOf(DevelopmentEntity("dev", "topic", "Dev", "", 1000L, "UNVERIFIED")))

        dao.upsertDomainPacks(listOf(pack.copy(title = "Pack 2")))
        dao.upsertTopics(listOf(topic.copy(name = "Topic 2")))

        assertEquals("Topic 2", dao.getAllTopics().first().single().name)
        assertEquals(1, dao.getDevelopmentsForTopic("topic").first().size)
    }

    @Test
    fun scopedMutations_cannotModifyOtherUserRecord() = runBlocking {
        conversationDao.upsertConversation(
            ConversationEntity(
                id = "conv-alice-safe",
                userId = userA,
                title = "Alice Safe Data",
                createdAt = 1000L,
                updatedAt = 1000L
            )
        )

        conversationDao.deleteConversation("conv-alice-safe", userB)

        val aliceConv = conversationDao.getConversationByIdOnce("conv-alice-safe", userA)
        assertNotNull(aliceConv)
        assertEquals("Alice Safe Data", aliceConv?.title)
    }

    @Test
    fun savedResearch_strictUserScoping() = runBlocking {
        savedResearchDao.upsertSavedResearch(
            SavedResearchEntity(
                id = "research-alice",
                userId = userA,
                title = "Attention Mechanisms",
                summary = "Overview of transformers",
                topicName = "Deep Learning",
                savedAt = 1000L,
                evidenceStatus = "VERIFIED"
            )
        )

        val aliceList = savedResearchDao.getSavedResearch(userA).first()
        assertEquals(1, aliceList.size)

        val bobList = savedResearchDao.getSavedResearch(userB).first()
        assertTrue(bobList.isEmpty())

        savedResearchDao.deleteSavedResearch("research-alice", userB)

        val aliceListAfter = savedResearchDao.getSavedResearch(userA).first()
        assertEquals(1, aliceListAfter.size)
    }
}
