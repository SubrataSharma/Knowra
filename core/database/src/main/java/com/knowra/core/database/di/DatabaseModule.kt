package com.knowra.core.database.di

import android.content.Context
import androidx.room.Room
import com.knowra.core.database.KnowraDatabase
import com.knowra.core.database.dao.ChatMessageDao
import com.knowra.core.database.dao.ConversationDao
import com.knowra.core.database.dao.FollowedTopicDao
import com.knowra.core.database.dao.SavedResearchDao
import com.knowra.core.database.dao.UserNoteDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideKnowraDatabase(
        @ApplicationContext context: Context
    ): KnowraDatabase {
        return Room.databaseBuilder(
            context,
            KnowraDatabase::class.java,
            KnowraDatabase.DATABASE_NAME
        )
            .fallbackToDestructiveMigration(false)
            .build()
    }

    @Provides
    fun provideConversationDao(database: KnowraDatabase): ConversationDao {
        return database.conversationDao()
    }

    @Provides
    fun provideChatMessageDao(database: KnowraDatabase): ChatMessageDao {
        return database.chatMessageDao()
    }

    @Provides
    fun provideSavedResearchDao(database: KnowraDatabase): SavedResearchDao {
        return database.savedResearchDao()
    }

    @Provides
    fun provideUserNoteDao(database: KnowraDatabase): UserNoteDao {
        return database.userNoteDao()
    }

    @Provides
    fun provideFollowedTopicDao(database: KnowraDatabase): FollowedTopicDao {
        return database.followedTopicDao()
    }

    @Provides
    fun provideKnowledgeBaseDao(database: KnowraDatabase): com.knowra.core.database.dao.KnowledgeBaseDao {
        return database.knowledgeBaseDao()
    }

    @Provides
    fun provideUserMemoryDao(database: KnowraDatabase): com.knowra.core.database.dao.UserMemoryDao {
        return database.userMemoryDao()
    }
}
