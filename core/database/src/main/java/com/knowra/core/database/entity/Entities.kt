package com.knowra.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "conversations",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["userId", "updatedAt"])
    ]
)
data class ConversationEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messageCount: Int = 0,
    val isSaved: Boolean = false,
    val isSynced: Boolean = false,
    val syncStatus: String = "SYNCED"
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversationId"]),
        Index(value = ["userId"]),
        Index(value = ["conversationId", "userId"]),
        Index(value = ["userId", "timestamp"])
    ]
)
data class ChatMessageEntity(
    @PrimaryKey
    val id: String,
    val conversationId: String,
    val userId: String,
    val role: String,
    val content: String,
    val directAnswer: String? = null,
    val detailedExplanation: String? = null,
    val keyFindingsJson: String? = null,
    val citationsJson: String? = null,
    val followUpsJson: String? = null,
    val verificationStatus: String? = null,
    val timestamp: Long,
    val isAudioAvailable: Boolean = false,
    val isSynced: Boolean = false,
    val syncStatus: String = "SYNCED",
    val messageStatus: String = "COMPLETED"
)

@Entity(
    tableName = "saved_research",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["userId", "savedAt"])
    ]
)
data class SavedResearchEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val title: String,
    val summary: String,
    val topicName: String,
    val savedAt: Long,
    val evidenceStatus: String,
    val directAnswer: String? = null,
    val detailedExplanation: String? = null,
    val citationsJson: String? = null,
    val isSynced: Boolean = false,
    val syncStatus: String = "SYNCED"
)

@Entity(
    tableName = "user_notes",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["userId", "updatedAt"])
    ]
)
data class UserNoteEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val title: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isSynced: Boolean = false,
    val syncStatus: String = "SYNCED"
)

@Entity(
    tableName = "followed_topics",
    primaryKeys = ["userId", "topicId"],
    indices = [
        Index(value = ["userId"])
    ]
)
data class FollowedTopicEntity(
    val userId: String,
    val topicId: String,
    val topicName: String,
    val followedAt: Long,
    val isSynced: Boolean = false,
    val syncStatus: String = "SYNCED"
)
