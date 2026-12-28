package com.knowra.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.knowra.core.database.entity.FollowedTopicEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FollowedTopicDao {

    @Query("SELECT * FROM followed_topics WHERE userId = :userId ORDER BY followedAt DESC")
    fun getFollowedTopics(userId: String): Flow<List<FollowedTopicEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun followTopic(topic: FollowedTopicEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFollowedTopics(topics: List<FollowedTopicEntity>)

    @Query("DELETE FROM followed_topics WHERE userId = :userId AND topicId = :topicId")
    suspend fun unfollowTopic(userId: String, topicId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM followed_topics WHERE userId = :userId AND topicId = :topicId)")
    suspend fun isTopicFollowed(userId: String, topicId: String): Boolean

    /** Removes topics that were unfollowed on another phone. Ones not uploaded yet stay. */
    @Query("DELETE FROM followed_topics WHERE userId = :userId AND isSynced = 1 AND topicId NOT IN (:remoteIds)")
    suspend fun deleteSyncedExcept(userId: String, remoteIds: List<String>)

    @Query("DELETE FROM followed_topics WHERE userId = :userId")
    suspend fun clearUserFollowedTopics(userId: String)

    @Query("SELECT * FROM followed_topics WHERE userId = :userId AND isSynced = 0")
    suspend fun getUnsyncedFollowedTopics(userId: String): List<FollowedTopicEntity>

    @Query("UPDATE followed_topics SET isSynced = 1, syncStatus = 'SYNCED' WHERE userId = :userId AND topicId = :topicId")
    suspend fun markSynced(userId: String, topicId: String)
}
