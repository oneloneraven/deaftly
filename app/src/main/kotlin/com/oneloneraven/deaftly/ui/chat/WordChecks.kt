package com.oneloneraven.deaftly.ui.chat

import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.correctWord
import com.oneloneraven.deaftly.core.chat.keepWord

class WordChecks internal constructor(
    private val change: ((Conversation) -> Conversation) -> Unit,
) {
    fun correct(
        messageId: Int,
        markStart: Int,
        replacement: String,
    ) {
        change { chat -> if (chat.hasMark(messageId, markStart)) chat.correctWord(messageId, markStart, replacement) else chat }
    }

    fun keep(
        messageId: Int,
        markStart: Int,
    ) {
        change { chat -> if (chat.hasMark(messageId, markStart)) chat.keepWord(messageId, markStart) else chat }
    }
}

private fun Conversation.hasMark(
    messageId: Int,
    markStart: Int,
): Boolean = messages.getOrNull(messageId)?.marks?.any { it.start == markStart } == true
