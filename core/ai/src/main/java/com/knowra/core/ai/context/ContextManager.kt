package com.knowra.core.ai.context

import com.knowra.core.ai.contract.AIHistoryMessage

class ContextManager(
    private val maxTurns: Int = 10,
    private val maxCharactersPerMessage: Int = 1200
) {
    fun compactHistory(history: List<AIHistoryMessage>): List<AIHistoryMessage> {
        val windowed = history.takeLast(maxTurns)
        return windowed.map { msg ->
            if (msg.content.length > maxCharactersPerMessage) {
                msg.copy(content = msg.content.take(maxCharactersPerMessage) + "… [content truncated for context]")
            } else {
                msg
            }
        }
    }
}
