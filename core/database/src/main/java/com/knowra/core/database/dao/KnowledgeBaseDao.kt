package com.knowra.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.knowra.core.database.entity.DevelopmentEntity
import com.knowra.core.database.entity.DomainPackEntity
import com.knowra.core.database.entity.SourceEntity
import com.knowra.core.database.entity.TopicEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeBaseDao {

    @Query("SELECT * FROM kb_domain_packs")
    fun getDomainPacks(): Flow<List<DomainPackEntity>>

    @Query("SELECT * FROM kb_topics WHERE domainPackId = :domainPackId")
    fun getTopicsForPack(domainPackId: String): Flow<List<TopicEntity>>

    @Query("SELECT * FROM kb_topics")
    fun getAllTopics(): Flow<List<TopicEntity>>

    @Query("SELECT * FROM kb_sources WHERE topicId = :topicId")
    fun getSourcesForTopic(topicId: String): Flow<List<SourceEntity>>

    @Query("SELECT * FROM kb_developments WHERE topicId = :topicId ORDER BY publishedAt DESC")
    fun getDevelopmentsForTopic(topicId: String): Flow<List<DevelopmentEntity>>

    @Query("SELECT * FROM kb_developments WHERE topicId IN (:topicIds) ORDER BY publishedAt DESC LIMIT :limit")
    fun getRecentDevelopmentsForTopics(topicIds: List<String>, limit: Int): Flow<List<DevelopmentEntity>>

    // Parents of cascading foreign keys must use @Upsert: REPLACE would delete their children.
    @Upsert
    suspend fun upsertDomainPacks(packs: List<DomainPackEntity>)

    @Upsert
    suspend fun upsertTopics(topics: List<TopicEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSources(sources: List<SourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDevelopments(developments: List<DevelopmentEntity>)

    @Query("DELETE FROM kb_domain_packs")
    suspend fun clearAll()
}
