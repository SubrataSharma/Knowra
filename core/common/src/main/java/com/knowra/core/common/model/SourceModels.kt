package com.knowra.core.common.model

enum class SourceType {
    WEB_PAGE,
    RSS_ENTRY,
    USER_TEXT,
    DOCUMENT
}

enum class RetrievalStatus {
    SUCCESS,
    FAILED,
    ACCESS_RESTRICTED,
    NOT_FOUND
}

data class CanonicalSource(
    val id: String,
    val canonicalUrl: String,
    val originalUrl: String,
    val publisher: String,
    val author: String? = null,
    val title: String,
    val publishedAt: Long? = null,
    val retrievedAt: Long = System.currentTimeMillis(),
    val contentHash: String,
    val extractedText: String,
    val sourceType: SourceType = SourceType.WEB_PAGE,
    val retrievalStatus: RetrievalStatus = RetrievalStatus.SUCCESS
)
