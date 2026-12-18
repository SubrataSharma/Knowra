package com.knowra.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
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

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        SavedResearchEntity::class,
        UserNoteEntity::class,
        FollowedTopicEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KnowraDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun savedResearchDao(): SavedResearchDao
    abstract fun userNoteDao(): UserNoteDao
    abstract fun followedTopicDao(): FollowedTopicDao

    companion object {
        const val DATABASE_NAME = "knowra_database.db"
    }
}
