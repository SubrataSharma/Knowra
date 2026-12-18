package com.knowra.feature.chat.domain.model

import com.knowra.core.ai.contract.ResearchResponse

enum class MessageStatus {
    COMPLETED,
    STREAMING,
    INTERRUPTED,
    FAILED
}

data class Conversation(
    val id: String,
    val userId: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messageCount: Int = 0,
    val isSaved: Boolean = false,
    val syncStatus: String = "SYNCED"
)

data class Message(
    val id: String,
    val conversationId: String,
    val userId: String,
    val role: String,
    val content: String,
    val researchResponse: ResearchResponse? = null,
    val timestamp: Long,
    val isStreaming: Boolean = false,
    val status: MessageStatus = MessageStatus.COMPLETED
)
