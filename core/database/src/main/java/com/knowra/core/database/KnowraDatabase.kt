package com.knowra.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.knowra.core.database.dao.ChatMessageDao
import com.knowra.core.database.dao.ConversationDao
import com.knowra.core.database.dao.FollowedTopicDao
import com.knowra.core.database.dao.SavedResearchDao
import com.knowra.core.database.dao.UserNoteDao
import com.knowra.core.database.dao.KnowledgeBaseDao
import com.knowra.core.database.dao.UserMemoryDao
import com.knowra.core.database.entity.ChatMessageEntity
import com.knowra.core.database.entity.ConversationEntity
import com.knowra.core.database.entity.DevelopmentEntity
import com.knowra.core.database.entity.DomainPackEntity
import com.knowra.core.database.entity.FollowedTopicEntity
import com.knowra.core.database.entity.SavedResearchEntity
import com.knowra.core.database.entity.SourceEntity
import com.knowra.core.database.entity.TopicEntity
import com.knowra.core.database.entity.UserMemoryEntity
import com.knowra.core.database.entity.UserNoteEntity

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        SavedResearchEntity::class,
        UserNoteEntity::class,
        FollowedTopicEntity::class,
        DomainPackEntity::class,
        TopicEntity::class,
        SourceEntity::class,
        DevelopmentEntity::class,
        UserMemoryEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class KnowraDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun savedResearchDao(): SavedResearchDao
    abstract fun userNoteDao(): UserNoteDao
    abstract fun followedTopicDao(): FollowedTopicDao
    abstract fun knowledgeBaseDao(): KnowledgeBaseDao
    abstract fun userMemoryDao(): UserMemoryDao

    companion object {
        const val DATABASE_NAME = "knowra_database.db"
    }
}
