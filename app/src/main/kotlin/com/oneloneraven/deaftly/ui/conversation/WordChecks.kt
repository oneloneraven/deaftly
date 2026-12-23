package com.oneloneraven.deaftly.ui.conversation

import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.correctWord
import com.oneloneraven.deaftly.core.chat.keepWord

class WordChecks internal constructor(
    private val change: ((Conversation) -> Conversation) -> Unit,
    private val current: () -> Conversation? = { null },
    private val trace: (String, Map<String, Any>) -> Unit = { _, _ -> },
) {
    fun correct(
        messageId: Int,
        markStart: Int,
        replacement: String,
    ) {
        current()?.correction(messageId, markStart, replacement)?.let { trace("corrected", it) }
        change { chat -> if (chat.hasMark(messageId, markStart)) chat.correctWord(messageId, markStart, replacement) else chat }
    }

    fun keep(
        messageId: Int,
        markStart: Int,
    ) {
        current()?.correction(messageId, markStart, null)?.let { trace("kept", it) }
        change { chat -> if (chat.hasMark(messageId, markStart)) chat.keepWord(messageId, markStart) else chat }
    }
}

private fun Conversation.hasMark(
    messageId: Int,
    markStart: Int,
): Boolean = messages.getOrNull(messageId)?.marks?.any { it.start == markStart } == true

internal fun Conversation.correction(
    messageId: Int,
    markStart: Int,
    replacement: String?,
): Map<String, Any>? =
    messages.getOrNull(messageId)?.let { message ->
        message.marks.firstOrNull { it.start == markStart }?.let { mark ->
            val text = message.plainText
            val details = mapOf("text" to text, "marked" to text.substring(mark.start, mark.end), "alternatives" to mark.alternatives)
            if (replacement == null) details else details + ("replacement" to replacement)
        }
    }
