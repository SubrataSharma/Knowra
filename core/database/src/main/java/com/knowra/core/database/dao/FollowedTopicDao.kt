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
    suspend fun followTopic(item: FollowedTopicEntity)

    @Query("DELETE FROM followed_topics WHERE topicId = :topicId AND userId = :userId")
    suspend fun unfollowTopic(topicId: String, userId: String)

    @Query("DELETE FROM followed_topics WHERE userId = :userId")
    suspend fun clearUserFollowedTopics(userId: String)
}
