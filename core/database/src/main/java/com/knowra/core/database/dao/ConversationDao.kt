package com.knowra.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.knowra.core.database.entity.ConversationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {

    @Query("SELECT * FROM conversations WHERE userId = :userId ORDER BY updatedAt DESC")
    fun getConversations(userId: String): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id AND userId = :userId LIMIT 1")
    fun getConversationById(id: String, userId: String): Flow<ConversationEntity?>

    @Query("SELECT * FROM conversations WHERE id = :id AND userId = :userId LIMIT 1")
    suspend fun getConversationByIdOnce(id: String, userId: String): ConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ConversationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversations(conversations: List<ConversationEntity>)

    @Query("DELETE FROM conversations WHERE id = :id AND userId = :userId")
    suspend fun deleteConversation(id: String, userId: String)

    @Query("UPDATE conversations SET isSaved = :isSaved WHERE id = :id AND userId = :userId")
    suspend fun updateSaveStatus(id: String, userId: String, isSaved: Boolean)

    @Query("SELECT * FROM conversations WHERE userId = :userId AND (isSynced = 0 OR syncStatus = 'PENDING')")
    suspend fun getUnsyncedConversations(userId: String): List<ConversationEntity>

    @Query("UPDATE conversations SET isSynced = 1, syncStatus = 'SYNCED' WHERE id = :id AND userId = :userId")
    suspend fun markSynced(id: String, userId: String)

    @Query("UPDATE conversations SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun updateSyncStatus(id: String, userId: String, status: String)

    @Query("DELETE FROM conversations WHERE userId = :userId")
    suspend fun clearUserConversations(userId: String)
}
