package com.knowra.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "kb_domain_packs"
)
data class DomainPackEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val isCurated: Boolean
)

@Entity(
    tableName = "kb_topics",
    foreignKeys = [
        ForeignKey(
            entity = DomainPackEntity::class,
            parentColumns = ["id"],
            childColumns = ["domainPackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["domainPackId"])
    ]
)
data class TopicEntity(
    @PrimaryKey
    val id: String,
    val domainPackId: String,
    val name: String,
    val description: String
)

@Entity(
    tableName = "kb_sources",
    indices = [
        Index(value = ["topicId"])
    ]
)
data class SourceEntity(
    @PrimaryKey
    val id: String,
    val topicId: String,
    val title: String,
    val publisher: String,
    val url: String?,
    val isPeerReviewed: Boolean = false,
    val canonicalUrl: String? = null,
    val originalUrl: String? = null,
    val author: String? = null,
    val contentHash: String? = null,
    val retrievedAt: Long = System.currentTimeMillis(),
    val sourceType: String = "WEB_PAGE",
    val retrievalStatus: String = "SUCCESS"
)

@Entity(
    tableName = "kb_developments",
    foreignKeys = [
        ForeignKey(
            entity = TopicEntity::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["topicId"]),
        Index(value = ["publishedAt"])
    ]
)
data class DevelopmentEntity(
    @PrimaryKey
    val id: String,
    val topicId: String,
    val title: String,
    val summary: String,
    val publishedAt: Long,
    val evidenceStatus: String
)
