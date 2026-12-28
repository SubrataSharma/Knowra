package com.knowra.feature.chat.domain.usecase

import com.knowra.core.ai.context.ContextManager
import com.knowra.core.ai.contract.AIException
import com.knowra.core.ai.contract.AIHistoryMessage
import com.knowra.core.ai.contract.AIRequest
import com.knowra.core.ai.contract.LLMProvider
import com.knowra.core.ai.contract.ModelTier
import com.knowra.core.ai.contract.TokenUsage
import com.knowra.core.ai.parsing.GroundedAnswer
import com.knowra.core.ai.prompt.PromptManager
import com.knowra.core.ai.usage.TokenUsageTracker
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.common.auth.AuthRepository
import com.knowra.core.common.model.VoiceLanguage
import com.knowra.core.firebase.library.UserLibrary
import com.knowra.feature.chat.domain.model.Conversation
import com.knowra.feature.chat.domain.model.Message
import com.knowra.feature.chat.domain.model.MessageStatus
import com.knowra.feature.chat.domain.repository.ChatRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject

sealed interface ResearchStreamEvent {
    data class UserMessageCreated(val userMessage: Message, val conversation: Conversation) : ResearchStreamEvent
    data class StreamingChunk(val accumulatedText: String) : ResearchStreamEvent
    data class Completed(val assistantMessage: Message) : ResearchStreamEvent
    data class Failed(val error: AppError, val cause: Throwable? = null) : ResearchStreamEvent
}

class SendResearchMessageUseCase @Inject constructor(
    private val chatRepository: ChatRepository,
    private val llmProvider: LLMProvider,
    private val authRepository: AuthRepository,
    private val tokenUsageTracker: TokenUsageTracker,
    private val library: UserLibrary? = null
) {
    private val contextManager = ContextManager(maxTurns = 10)

    operator fun invoke(
        prompt: String,
        targetConversationId: String?,
        tier: ModelTier,
        title: String? = null,
        language: VoiceLanguage = VoiceLanguage.ENGLISH,
        requiresSearch: Boolean = false
    ): Flow<ResearchStreamEvent> = flow {
        // 1. Request validation
        val trimmedPrompt = prompt.trim()
        if (trimmedPrompt.isBlank()) {
            emit(ResearchStreamEvent.Failed(AppError.AIError.InferenceFailed("Prompt cannot be blank.")))
            return@flow
        }

        // 2. User & conversation validation
        val userId = authRepository.getCurrentUserId()
        if (userId.isNullOrBlank()) {
            emit(ResearchStreamEvent.Failed(AppError.AuthError.Unauthenticated("User must be authenticated to perform research.")))
            return@flow
        }

        if (!tokenUsageTracker.hasAvailableQuota()) {
            emit(ResearchStreamEvent.Failed(AppError.AIError.QuotaExceeded("This phone has reached its daily limit for questions. It starts again tomorrow.")))
            return@flow
        }

        val now = System.currentTimeMillis()
        val existing = targetConversationId?.let { chatRepository.getConversationOnce(it, userId) }
        val conversation = existing ?: when (
            val created = chatRepository.createConversation(
                userId = userId,
                title = title ?: trimmedPrompt.take(60).replace("\n", " ").trim(),
                id = targetConversationId ?: UUID.randomUUID().toString()
            )
        ) {
            is Result.Success -> created.data
            is Result.Failure -> {
                emit(ResearchStreamEvent.Failed(created.error, created.cause))
                return@flow
            }
            is Result.Loading -> return@flow
        }

        // 3. User message created and immediately persisted
        val userMessage = Message(
            id = UUID.randomUUID().toString(),
            conversationId = conversation.id,
            userId = userId,
            role = "USER",
            content = trimmedPrompt,
            timestamp = now
        )
        val saveUserMsgResult = chatRepository.saveMessage(userMessage)
        if (saveUserMsgResult is Result.Failure) {
            emit(ResearchStreamEvent.Failed(saveUserMsgResult.error, saveUserMsgResult.cause))
            return@flow
        }
        emit(ResearchStreamEvent.UserMessageCreated(userMessage, conversation))

        // 4. Conversation history loading & context construction
        val pastMessages = runCatching {
            chatRepository.observeMessages(conversation.id, userId).first()
        }.getOrDefault(emptyList())

        val historyMessages = contextManager.compactHistory(
            // The new question is sent as the prompt, so it must not be in the history as well.
            pastMessages.filter { it.id != userMessage.id }
                .map { AIHistoryMessage(role = it.role, content = GroundedAnswer.removeSourceNumbers(it.content)) }
        )

        // 4b. The person's own notes
        val notes = runCatching { library?.notesFor(trimmedPrompt).orEmpty() }.getOrDefault(emptyList())

        val fullSystemInstruction = PromptManager.researchInstruction(LocalDate.now(), notes, language)

        val request = AIRequest(
            prompt = trimmedPrompt,
            history = historyMessages,
            systemInstruction = fullSystemInstruction,
            tier = tier,
            enableSearchGrounding = true,
            requiresSearch = requiresSearch
        )

        // 5 & 6. AI Provider Selection & Streaming
        val textAccumulator = StringBuilder()
        var usage: TokenUsage? = null
        var modelName: String? = null

        try {
            llmProvider.generateContentStream(request).collect { chunk ->
                if (chunk.text.isNotEmpty()) {
                    textAccumulator.append(chunk.text)
                    emit(ResearchStreamEvent.StreamingChunk(textAccumulator.toString()))
                }

                usage = chunk.tokenUsage ?: usage
                modelName = chunk.modelName ?: modelName

                // 7 & 8. Sources and the evidence rating come from Google Search, not from the text
                if (chunk.isComplete) {
                    val rawOutput = textAccumulator.toString()
                    if (rawOutput.isBlank()) {
                        emit(ResearchStreamEvent.Failed(AppError.AIError.InferenceFailed("The AI sent an empty answer. Please try again.")))
                    } else {
                        val answer = GroundedAnswer.build(rawOutput, chunk.grounding)
                        // Heard as well as seen, because the evidence rating is only on the screen.
                        val parsed = if (!chunk.isFromMemory) answer else
                            answer.copy(directAnswer = "${fromMemory(language)} ${answer.directAnswer}".trim())
                        val assistantMessage = Message(
                            id = UUID.randomUUID().toString(),
                            conversationId = conversation.id,
                            userId = userId,
                            role = "ASSISTANT",
                            content = parsed.directAnswer.ifBlank { rawOutput },
                            researchResponse = parsed,
                            timestamp = System.currentTimeMillis()
                        )

                        // 9. Local persistence
                        chatRepository.saveMessage(assistantMessage)
                        emit(ResearchStreamEvent.Completed(assistantMessage))
                    }
                }
            }
        } catch (e: CancellationException) {
            // Preserve CancellationException for coroutines structured concurrency
            val partialText = textAccumulator.toString()
            if (partialText.isNotBlank()) {
                val parsed = GroundedAnswer.build(partialText, grounding = null)
                val interrupted = Message(
                    id = UUID.randomUUID().toString(),
                    conversationId = conversation.id,
                    userId = userId,
                    role = "ASSISTANT",
                    content = parsed.directAnswer.ifBlank { partialText },
                    researchResponse = parsed,
                    timestamp = System.currentTimeMillis(),
                    status = MessageStatus.INTERRUPTED
                )
                // This coroutine is already cancelled, so an ordinary save would be cancelled too.
                // The screen gets the message from the database.
                withContext(NonCancellable) { chatRepository.saveMessage(interrupted) }
            }
            throw e
        } catch (e: AIException) {
            emit(ResearchStreamEvent.Failed(e.error, e))
        } catch (e: Exception) {
            // 11. Error handling - propagate real error
            val appError = AppError.AIError.InferenceFailed(e.localizedMessage ?: "Inference error occurred.")
            emit(ResearchStreamEvent.Failed(appError, e))
        } finally {
            // Once per question, also when it was stopped or failed halfway.
            usage?.let { tokenUsageTracker.recordUsage(it.promptTokens, it.candidateTokens, it.estimatedCostMicros, modelName) }
        }
    }

    private fun fromMemory(language: VoiceLanguage) = when (language) {
        VoiceLanguage.ENGLISH -> "I can't search the web right now, so this is from memory and may be out of date."
        VoiceLanguage.BENGALI -> "এখন ওয়েবে খুঁজতে পারছি না, তাই এটা আমার আগের জানা থেকে বলছি, পুরোনো হতে পারে।"
        VoiceLanguage.HINDI -> "अभी वेब पर खोज नहीं हो पा रही है, इसलिए यह पहले की जानकारी है और पुरानी हो सकती है।"
    }
}
