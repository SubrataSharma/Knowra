package com.knowra.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.knowra.core.database.entity.UserMemoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserMemoryDao {

    @Query("SELECT * FROM user_memory WHERE userId = :userId ORDER BY updatedAt DESC")
    fun getUserMemories(userId: String): Flow<List<UserMemoryEntity>>

    @Query("SELECT * FROM user_memory WHERE userId = :userId ORDER BY updatedAt DESC")
    suspend fun getUserMemoriesOnce(userId: String): List<UserMemoryEntity>

    @Query("SELECT * FROM user_memory WHERE userId = :userId AND category = :category ORDER BY updatedAt DESC")
    fun getMemoriesByCategory(userId: String, category: String): Flow<List<UserMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(memory: UserMemoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemories(memories: List<UserMemoryEntity>)

    @Query("DELETE FROM user_memory WHERE id = :id AND userId = :userId")
    suspend fun deleteMemory(id: String, userId: String)

    @Query("DELETE FROM user_memory WHERE userId = :userId")
    suspend fun clearUserMemories(userId: String)
}
