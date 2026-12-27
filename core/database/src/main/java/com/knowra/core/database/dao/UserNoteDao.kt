package com.knowra.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.knowra.core.database.entity.UserNoteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserNoteDao {

    @Query("SELECT * FROM user_notes WHERE userId = :userId ORDER BY updatedAt DESC")
    fun getUserNotes(userId: String): Flow<List<UserNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: UserNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<UserNoteEntity>)

    @Query("DELETE FROM user_notes WHERE id = :id AND userId = :userId")
    suspend fun deleteNote(id: String, userId: String)

    /** Removes notes that were deleted on another phone. Ones not uploaded yet stay. */
    @Query("DELETE FROM user_notes WHERE userId = :userId AND isSynced = 1 AND id NOT IN (:remoteIds)")
    suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>)

    @Query("DELETE FROM user_notes WHERE userId = :userId")
    suspend fun clearUserNotes(userId: String)

    @Query("SELECT * FROM user_notes WHERE userId = :userId AND isSynced = 0")
    suspend fun getUnsyncedNotes(userId: String): List<UserNoteEntity>

    @Query("UPDATE user_notes SET isSynced = 1, syncStatus = 'SYNCED' WHERE id = :id AND userId = :userId")
    suspend fun markSynced(id: String, userId: String)
}
