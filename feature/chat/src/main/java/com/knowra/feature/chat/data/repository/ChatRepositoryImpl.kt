package com.knowra.feature.chat.data.repository

import com.knowra.core.ai.contract.EvidenceStatus
import com.knowra.core.ai.contract.ResearchResponse
import com.knowra.core.ai.parsing.decodeSourceNames
import com.knowra.core.ai.parsing.encodeSourceNames
import com.knowra.core.ai.parsing.toSavedList
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.database.dao.ChatMessageDao
import com.knowra.core.database.dao.ConversationDao
import com.knowra.core.database.entity.ChatMessageEntity
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.firebase.firestore.FirestoreSyncManager
import com.knowra.feature.chat.domain.model.Conversation
import com.knowra.feature.chat.domain.model.Message
import com.knowra.feature.chat.domain.repository.ChatRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ChatRepositoryImpl @Inject constructor(
    private val conversationDao: ConversationDao,
    private val chatMessageDao: ChatMessageDao,
    private val firestoreSyncManager: FirestoreSyncManager? = null
) : ChatRepository {

    private val syncScope = CoroutineScope(Dispatchers.IO)

    // Google's terms let the app save an answer's text but not its links, so those stay in memory only.
    private val answersWithLinks = ConcurrentHashMap<String, ResearchResponse>()

    override fun observeConversations(userId: String): Flow<List<Conversation>> {
        // Trigger background sync when observing
        firestoreSyncManager?.let { sync ->
            syncScope.launch { sync.syncConversations(userId) }
        }

        return conversationDao.getConversations(userId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeMessages(conversationId: String, userId: String): Flow<List<Message>> {
        // Trigger background message sync when observing conversation
        firestoreSyncManager?.let { sync ->
            syncScope.launch { sync.syncMessages(conversationId, userId) }
        }

        return chatMessageDao.getMessagesForConversation(conversationId, userId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getConversationOnce(conversationId: String, userId: String): Conversation? {
        return conversationDao.getConversationByIdOnce(conversationId, userId)?.toDomain()
    }

    override suspend fun createConversation(userId: String, title: String, id: String): Result<Conversation> {
        val now = System.currentTimeMillis()
        val entity = ConversationEntity(
            id = id,
            userId = userId,
            title = title,
            createdAt = now,
            updatedAt = now,
            isSynced = false,
            syncStatus = "PENDING"
        )
        return try {
            conversationDao.upsertConversation(entity)
            // Asynchronously sync to Firestore
            firestoreSyncManager?.let { sync ->
                syncScope.launch { sync.syncConversations(userId) }
            }
            Result.success(entity.toDomain())
        } catch (e: Exception) {
            Result.failure(AppError.DatabaseError.PersistenceFailed("Failed to create conversation: ${e.message}"), e)
        }
    }

    override suspend fun renameConversation(conversationId: String, userId: String, title: String): Result<Unit> {
        return try {
            val existing = conversationDao.getConversationByIdOnce(conversationId, userId)
                ?: return Result.failure(AppError.DatabaseError.RecordNotFound("Conversation not found."))
            val updated = existing.copy(
                title = title,
                updatedAt = System.currentTimeMillis(),
                isSynced = false,
                syncStatus = "PENDING"
            )
            conversationDao.upsertConversation(updated)
            firestoreSyncManager?.let { sync ->
                syncScope.launch { sync.syncConversations(userId) }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(AppError.DatabaseError.PersistenceFailed("Failed to rename conversation: ${e.message}"), e)
        }
    }

    override suspend fun deleteConversation(conversationId: String, userId: String): Result<Unit> {
        return try {
            conversationDao.deleteConversation(conversationId, userId)
            firestoreSyncManager?.let { sync ->
                syncScope.launch { sync.deleteConversationRemote(conversationId, userId) }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(AppError.DatabaseError.PersistenceFailed("Failed to delete conversation: ${e.message}"), e)
        }
    }

    override suspend fun saveMessage(message: Message): Result<Unit> {
        return try {
            val entity = ChatMessageEntity(
                id = message.id,
                conversationId = message.conversationId,
                userId = message.userId,
                role = message.role,
                content = message.content,
                directAnswer = message.researchResponse?.directAnswer,
                detailedExplanation = message.researchResponse?.detailedExplanation,
                keyFindingsJson = message.researchResponse?.keyFindings?.joinToString("||"),
                citationsJson = message.researchResponse?.let { encodeSourceNames(it.citations) },
                followUpsJson = message.researchResponse?.suggestedFollowUps?.joinToString("||"),
                verificationStatus = message.researchResponse?.evidenceStatus?.name,
                timestamp = message.timestamp,
                isSynced = false,
                syncStatus = "PENDING",
                messageStatus = message.status.name
            )
            message.researchResponse?.let { answersWithLinks[message.id] = it }
            chatMessageDao.upsertMessage(entity)
            conversationDao.getConversationByIdOnce(message.conversationId, message.userId)?.let {
                conversationDao.upsertConversation(
                    it.copy(
                        updatedAt = message.timestamp.coerceAtLeast(it.updatedAt + 1),
                        isSynced = false,
                        syncStatus = "PENDING"
                    )
                )
            }
            // Pushes the conversation and its new messages.
            firestoreSyncManager?.let { sync ->
                syncScope.launch { sync.syncConversations(message.userId) }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(AppError.DatabaseError.PersistenceFailed("Failed to save message: ${e.message}"), e)
        }
    }

    private fun ConversationEntity.toDomain(): Conversation = Conversation(
        id = id,
        userId = userId,
        title = title,
        createdAt = createdAt,
        updatedAt = updatedAt,
        messageCount = messageCount,
        isSaved = isSaved,
        syncStatus = syncStatus
    )

    private fun ChatMessageEntity.toDomain(): Message {
        val savedAnswer = directAnswer?.takeIf { it.isNotBlank() }?.let { answer ->
            val sources = decodeSourceNames(citationsJson)
            ResearchResponse(
                directAnswer = answer,
                detailedExplanation = detailedExplanation.orEmpty(),
                keyFindings = keyFindingsJson.toSavedList(),
                citations = sources.orEmpty(),
                suggestedFollowUps = followUpsJson.toSavedList(),
                // Older answers were rated on sources the model wrote itself, so their rating means nothing.
                evidenceStatus = verificationStatus
                    ?.takeIf { sources != null }
                    ?.let { runCatching { EvidenceStatus.valueOf(it) }.getOrNull() }
                    ?: EvidenceStatus.UNVERIFIED
            )
        }

        return Message(
            id = id,
            conversationId = conversationId,
            userId = userId,
            role = role,
            content = content,
            researchResponse = answersWithLinks[id] ?: savedAnswer,
            timestamp = timestamp,
            status = runCatching { com.knowra.feature.chat.domain.model.MessageStatus.valueOf(messageStatus) }.getOrDefault(com.knowra.feature.chat.domain.model.MessageStatus.COMPLETED)
        )
    }
}
