package com.knowra.feature.chat.domain.usecase

import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.firebase.auth.AuthRepository
import com.knowra.feature.chat.domain.model.Conversation
import com.knowra.feature.chat.domain.model.Message
import com.knowra.feature.chat.domain.repository.ChatRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import javax.inject.Inject

class ObserveConversationsUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository
) {
    operator fun invoke(): Flow<List<Conversation>> {
        val userId = authRepository.getCurrentUserId() ?: return emptyFlow()
        return chatRepository.observeConversations(userId)
    }
}

class ObserveMessagesUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository
) {
    operator fun invoke(conversationId: String): Flow<List<Message>> {
        val userId = authRepository.getCurrentUserId() ?: return emptyFlow()
        return chatRepository.observeMessages(conversationId, userId)
    }
}

class CreateConversationUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(initialTitle: String = "Research Session"): Result<Conversation> {
        val userId = authRepository.getCurrentUserId()
            ?: return Result.failure(AppError.AuthError.Unauthenticated("User is not authenticated."))
        return chatRepository.createConversation(userId, initialTitle)
    }
}

class RenameConversationUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(conversationId: String, newTitle: String): Result<Unit> {
        val userId = authRepository.getCurrentUserId()
            ?: return Result.failure(AppError.AuthError.Unauthenticated("User is not authenticated."))
        return chatRepository.renameConversation(conversationId, userId, newTitle)
    }
}

class DeleteConversationUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(conversationId: String): Result<Unit> {
        val userId = authRepository.getCurrentUserId()
            ?: return Result.failure(AppError.AuthError.Unauthenticated("User is not authenticated."))
        return chatRepository.deleteConversation(conversationId, userId)
    }
}
