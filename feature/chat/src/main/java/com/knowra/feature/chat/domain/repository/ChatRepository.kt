package com.knowra.feature.chat.domain.repository

import com.knowra.core.common.Result
import com.knowra.feature.chat.domain.model.Conversation
import com.knowra.feature.chat.domain.model.Message
import kotlinx.coroutines.flow.Flow
import java.util.UUID

interface ChatRepository {
    fun observeConversations(userId: String): Flow<List<Conversation>>
    fun observeMessages(conversationId: String, userId: String): Flow<List<Message>>
    suspend fun getConversationOnce(conversationId: String, userId: String): Conversation?
    suspend fun createConversation(
        userId: String,
        title: String,
        id: String = UUID.randomUUID().toString()
    ): Result<Conversation>
    suspend fun renameConversation(conversationId: String, userId: String, title: String): Result<Unit>
    suspend fun deleteConversation(conversationId: String, userId: String): Result<Unit>
    suspend fun saveMessage(message: Message): Result<Unit>
}
