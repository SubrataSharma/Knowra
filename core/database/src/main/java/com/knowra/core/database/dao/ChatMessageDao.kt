package com.knowra.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.knowra.core.database.entity.ChatMessageEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatMessageDao {

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId AND userId = :userId ORDER BY timestamp ASC")
    fun getMessagesForConversation(conversationId: String, userId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getMessageOnce(id: String, userId: String): ChatMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<ChatMessageEntity>)

    @Query("DELETE FROM chat_messages WHERE id = :id AND userId = :userId")
    suspend fun deleteMessage(id: String, userId: String)

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId AND userId = :userId")
    suspend fun deleteMessagesForConversation(conversationId: String, userId: String)

    @Query("SELECT * FROM chat_messages WHERE userId = :userId AND (isSynced = 0 OR syncStatus = 'PENDING')")
    suspend fun getUnsyncedMessages(userId: String): List<ChatMessageEntity>

    @Query("UPDATE chat_messages SET isSynced = 1, syncStatus = 'SYNCED' WHERE id = :id AND userId = :userId")
    suspend fun markSynced(id: String, userId: String)

    @Query("UPDATE chat_messages SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun updateSyncStatus(id: String, userId: String, status: String)

    @Query("DELETE FROM chat_messages WHERE userId = :userId")
    suspend fun clearUserMessages(userId: String)
}
