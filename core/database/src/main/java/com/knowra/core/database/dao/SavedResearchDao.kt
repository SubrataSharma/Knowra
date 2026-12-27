package com.knowra.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.knowra.core.database.entity.SavedResearchEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedResearchDao {

    @Query("SELECT * FROM saved_research WHERE userId = :userId ORDER BY savedAt DESC")
    fun getSavedResearch(userId: String): Flow<List<SavedResearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedResearch(item: SavedResearchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedResearchList(items: List<SavedResearchEntity>)

    @Query("DELETE FROM saved_research WHERE id = :id AND userId = :userId")
    suspend fun deleteSavedResearch(id: String, userId: String)

    @Query("SELECT * FROM saved_research WHERE userId = :userId AND (isSynced = 0 OR syncStatus = 'PENDING')")
    suspend fun getUnsyncedSavedResearch(userId: String): List<SavedResearchEntity>

    @Query("UPDATE saved_research SET isSynced = 1, syncStatus = 'SYNCED' WHERE id = :id AND userId = :userId")
    suspend fun markSynced(id: String, userId: String)

    @Query("UPDATE saved_research SET syncStatus = :status WHERE id = :id AND userId = :userId")
    suspend fun updateSyncStatus(id: String, userId: String, status: String)

    /** Removes answers that were deleted on another phone. Ones not uploaded yet stay. */
    @Query("DELETE FROM saved_research WHERE userId = :userId AND isSynced = 1 AND id NOT IN (:remoteIds)")
    suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>)

    @Query("DELETE FROM saved_research WHERE userId = :userId")
    suspend fun clearUserSavedResearch(userId: String)
}
