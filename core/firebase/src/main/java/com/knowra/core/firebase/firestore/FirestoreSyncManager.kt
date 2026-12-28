package com.knowra.core.firebase.firestore

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.knowra.core.common.AppError
import com.knowra.core.common.ErrorMapper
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
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FirestoreSyncManager @Inject constructor(
    private val conversationDao: ConversationDao,
    private val chatMessageDao: ChatMessageDao,
    private val savedResearchDao: SavedResearchDao,
    private val userNoteDao: UserNoteDao,
    private val followedTopicDao: FollowedTopicDao,
    private val knowledgeRepository: FirestoreKnowledgeRepository? = null,
    @ApplicationContext private val context: Context
) {
    private val tag = "FirestoreSyncManager"

    private val isFirebaseInitialized: Boolean
        get() = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

    private val firestore: FirebaseFirestore?
        get() = if (isFirebaseInitialized) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null

    suspend fun syncAll(userId: String): Result<Unit> {
        if (!isFirebaseInitialized) return Result.success(Unit)

        val kbResult = knowledgeRepository?.syncKnowledgeBase() ?: Result.success(Unit)
        val convResult = syncConversations(userId)
        val researchResult = syncSavedResearch(userId)
        val notesResult = syncUserNotes(userId)
        val topicsResult = syncFollowedTopics(userId)

        return if (kbResult is Result.Failure) kbResult
        else if (convResult is Result.Failure) convResult
        else if (researchResult is Result.Failure) researchResult
        else if (notesResult is Result.Failure) notesResult
        else topicsResult
    }

    suspend fun syncConversations(userId: String): Result<Unit> {
        val db = firestore ?: return Result.success(Unit)

        return try {
            val userDoc = db.collection("users").document(userId)
            val convCollection = userDoc.collection("conversations")

            // 1. Push unsynced local conversations to Firestore
            val unsyncedLocals = conversationDao.getUnsyncedConversations(userId)
            for (conv in unsyncedLocals) {
                val data = hashMapOf(
                    "id" to conv.id,
                    "userId" to conv.userId,
                    "title" to conv.title,
                    "createdAt" to conv.createdAt,
                    "updatedAt" to conv.updatedAt,
                    "messageCount" to conv.messageCount,
                    "isSaved" to conv.isSaved
                )
                convCollection.document(conv.id).set(data, SetOptions.merge()).await()
                conversationDao.markSynced(conv.id, userId, conv.updatedAt)

                // Also sync its messages
                syncMessages(conv.id, userId)
            }

            // 2. Pull remote conversations and merge with Room (timestamp conflict resolution)
            val remoteDocs = convCollection.get().await()
            val remoteConversations = remoteDocs.documents.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val title = doc.getString("title") ?: "Research Session"
                val createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                val updatedAt = doc.getLong("updatedAt") ?: createdAt
                val msgCount = doc.getLong("messageCount")?.toInt() ?: 0
                val isSaved = doc.getBoolean("isSaved") ?: false

                ConversationEntity(
                    id = id,
                    userId = userId,
                    title = title,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                    messageCount = msgCount,
                    isSaved = isSaved,
                    isSynced = true,
                    syncStatus = "SYNCED"
                )
            }

            // Local edits made while this sync was running have not been pushed yet; keep them.
            val pendingIds = conversationDao.getUnsyncedConversations(userId).map { it.id }.toSet()
            val toStore = remoteConversations.filterNot { it.id in pendingIds }
            if (toStore.isNotEmpty()) {
                conversationDao.upsertConversations(toStore)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to sync conversations for user $userId", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }

    suspend fun syncMessages(conversationId: String, userId: String): Result<Unit> {
        val db = firestore ?: return Result.success(Unit)

        return try {
            val messagesCollection = db.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)
                .collection("messages")

            // 1. Push unsynced local messages
            val unsyncedMessages = chatMessageDao.getUnsyncedMessages(userId)
                .filter { it.conversationId == conversationId }

            for (msg in unsyncedMessages) {
                val data = hashMapOf(
                    "id" to msg.id,
                    "conversationId" to msg.conversationId,
                    "userId" to msg.userId,
                    "role" to msg.role,
                    "content" to msg.content,
                    "directAnswer" to (msg.directAnswer ?: ""),
                    "detailedExplanation" to (msg.detailedExplanation ?: ""),
                    "keyFindingsJson" to (msg.keyFindingsJson ?: ""),
                    "citationsJson" to (msg.citationsJson ?: ""),
                    "followUpsJson" to (msg.followUpsJson ?: ""),
                    "verificationStatus" to (msg.verificationStatus ?: ""),
                    "timestamp" to msg.timestamp,
                    "messageStatus" to msg.messageStatus
                )
                messagesCollection.document(msg.id).set(data, SetOptions.merge()).await()
                chatMessageDao.markSynced(msg.id, userId)
            }

            // 2. Pull remote messages
            val remoteDocs = messagesCollection.get().await()
            val remoteMessages = remoteDocs.documents.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val role = doc.getString("role") ?: "USER"
                val content = doc.getString("content") ?: ""
                val directAnswer = doc.getString("directAnswer")?.takeIf { it.isNotBlank() }
                val detailedExplanation = doc.getString("detailedExplanation")?.takeIf { it.isNotBlank() }
                val keyFindingsJson = doc.getString("keyFindingsJson")?.takeIf { it.isNotBlank() }
                val citationsJson = doc.getString("citationsJson")?.takeIf { it.isNotBlank() }
                val followUpsJson = doc.getString("followUpsJson")?.takeIf { it.isNotBlank() }
                val verificationStatus = doc.getString("verificationStatus")?.takeIf { it.isNotBlank() }
                val timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()

                ChatMessageEntity(
                    id = id,
                    conversationId = conversationId,
                    userId = userId,
                    role = role,
                    content = content,
                    directAnswer = directAnswer,
                    detailedExplanation = detailedExplanation,
                    keyFindingsJson = keyFindingsJson,
                    citationsJson = citationsJson,
                    followUpsJson = followUpsJson,
                    verificationStatus = verificationStatus,
                    timestamp = timestamp,
                    isSynced = true,
                    syncStatus = "SYNCED",
                    messageStatus = doc.getString("messageStatus") ?: "COMPLETED"
                )
            }

            if (remoteMessages.isNotEmpty()) {
                chatMessageDao.upsertMessages(remoteMessages)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to sync messages for conversation $conversationId", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }

    suspend fun syncSavedResearch(userId: String): Result<Unit> {
        val db = firestore ?: return Result.success(Unit)

        return try {
            val collection = db.collection("users").document(userId).collection("savedResearch")

            // Push unsynced
            val unsynced = savedResearchDao.getUnsyncedSavedResearch(userId)
            for (item in unsynced) {
                val data = hashMapOf(
                    "id" to item.id,
                    "userId" to item.userId,
                    "title" to item.title,
                    "summary" to item.summary,
                    "topicName" to item.topicName,
                    "savedAt" to item.savedAt,
                    "evidenceStatus" to item.evidenceStatus,
                    "directAnswer" to (item.directAnswer ?: ""),
                    "detailedExplanation" to (item.detailedExplanation ?: ""),
                    "citationsJson" to (item.citationsJson ?: "")
                )
                collection.document(item.id).set(data, SetOptions.merge()).await()
                savedResearchDao.markSynced(item.id, userId)
            }

            // Pull remote
            val remoteDocs = collection.get().await()
            val remoteItems = remoteDocs.documents.mapNotNull { doc ->
                SavedResearchEntity(
                    id = doc.getString("id") ?: doc.id,
                    userId = userId,
                    title = doc.getString("title") ?: "",
                    summary = doc.getString("summary") ?: "",
                    topicName = doc.getString("topicName") ?: "",
                    savedAt = doc.getLong("savedAt") ?: System.currentTimeMillis(),
                    evidenceStatus = doc.getString("evidenceStatus") ?: "UNVERIFIED",
                    directAnswer = doc.getString("directAnswer")?.takeIf { it.isNotBlank() },
                    detailedExplanation = doc.getString("detailedExplanation")?.takeIf { it.isNotBlank() },
                    citationsJson = doc.getString("citationsJson")?.takeIf { it.isNotBlank() },
                    isSynced = true,
                    syncStatus = "SYNCED"
                )
            }
            if (remoteItems.isNotEmpty()) {
                savedResearchDao.upsertSavedResearchList(remoteItems)
            }
            // Without a connection Firestore answers from its cache, which may miss items.
            if (!remoteDocs.metadata.isFromCache) {
                savedResearchDao.deleteSyncedExcept(userId, remoteItems.map { it.id })
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to sync saved research", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }

    suspend fun syncUserNotes(userId: String): Result<Unit> {
        val db = firestore ?: return Result.success(Unit)

        return try {
            val collection = db.collection("users").document(userId).collection("notes")

            val unsynced = userNoteDao.getUnsyncedNotes(userId)
            for (note in unsynced) {
                val data = hashMapOf(
                    "id" to note.id,
                    "userId" to note.userId,
                    "title" to note.title,
                    "content" to note.content,
                    "createdAt" to note.createdAt,
                    "updatedAt" to note.updatedAt
                )
                collection.document(note.id).set(data, SetOptions.merge()).await()
                userNoteDao.markSynced(note.id, userId)
            }

            val remoteDocs = collection.get().await()
            val remoteNotes = remoteDocs.documents.mapNotNull { doc ->
                UserNoteEntity(
                    id = doc.getString("id") ?: doc.id,
                    userId = userId,
                    title = doc.getString("title") ?: "",
                    content = doc.getString("content") ?: "",
                    createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
                    updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis(),
                    isSynced = true,
                    syncStatus = "SYNCED"
                )
            }
            if (remoteNotes.isNotEmpty()) {
                userNoteDao.upsertNotes(remoteNotes)
            }
            if (!remoteDocs.metadata.isFromCache) {
                userNoteDao.deleteSyncedExcept(userId, remoteNotes.map { it.id })
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to sync notes", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }

    suspend fun syncFollowedTopics(userId: String): Result<Unit> {
        val db = firestore ?: return Result.success(Unit)

        return try {
            val collection = db.collection("users").document(userId).collection("followedTopics")

            val unsynced = followedTopicDao.getUnsyncedFollowedTopics(userId)
            for (topic in unsynced) {
                val data = hashMapOf(
                    "userId" to topic.userId,
                    "topicId" to topic.topicId,
                    "topicName" to topic.topicName,
                    "followedAt" to topic.followedAt
                )
                collection.document(topic.topicId).set(data, SetOptions.merge()).await()
                followedTopicDao.markSynced(userId, topic.topicId)
            }

            val remoteDocs = collection.get().await()
            val remoteTopics = remoteDocs.documents.mapNotNull { doc ->
                val topicId = doc.getString("topicId") ?: doc.id
                FollowedTopicEntity(
                    userId = userId,
                    topicId = topicId,
                    topicName = doc.getString("topicName") ?: "",
                    followedAt = doc.getLong("followedAt") ?: System.currentTimeMillis(),
                    isSynced = true,
                    syncStatus = "SYNCED"
                )
            }
            if (remoteTopics.isNotEmpty()) {
                followedTopicDao.upsertFollowedTopics(remoteTopics)
            }
            if (!remoteDocs.metadata.isFromCache) {
                followedTopicDao.deleteSyncedExcept(userId, remoteTopics.map { it.topicId })
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to sync followed topics", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }

    /** Doesn't wait: without a connection, Firestore keeps the deletion and sends it later. */
    fun deleteSavedResearchRemote(id: String, userId: String) {
        firestore?.collection("users")?.document(userId)?.collection("savedResearch")?.document(id)?.delete()
    }

    /** Doesn't wait, like [deleteSavedResearchRemote]. */
    fun deleteNoteRemote(id: String, userId: String) {
        firestore?.collection("users")?.document(userId)?.collection("notes")?.document(id)?.delete()
    }

    /** Doesn't wait, like [deleteSavedResearchRemote]. */
    fun unfollowTopicRemote(topicId: String, userId: String) {
        firestore?.collection("users")?.document(userId)?.collection("followedTopics")?.document(topicId)?.delete()
    }

    /** Needs a connection, so that "cleared" is only said when the account's copy is gone too. */
    suspend fun deleteAllConversationsRemote(userId: String): Result<Unit> {
        val db = firestore ?: return Result.success(Unit)
        return try {
            val conversations = db.collection("users").document(userId).collection("conversations")
            for (conversation in conversations.get(Source.SERVER).await().documents) {
                val messages = conversation.reference.collection("messages").get(Source.SERVER).await()
                messages.documents.forEach { it.reference.delete().await() }
                conversation.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(tag, "Failed to delete remote conversations", e)
            Result.failure(ErrorMapper.fromThrowable(e), e)
        }
    }

    suspend fun deleteConversationRemote(conversationId: String, userId: String): Result<Unit> {
        val db = firestore ?: return Result.success(Unit)
        return try {
            val convDoc = db.collection("users")
                .document(userId)
                .collection("conversations")
                .document(conversationId)

            val messages = convDoc.collection("messages").get().await()
            for (msg in messages.documents) {
                msg.reference.delete().await()
            }
            convDoc.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(tag, "Failed to delete remote conversation $conversationId", e)
            Result.failure(ErrorMapper.fromThrowable(e))
        }
    }
}
