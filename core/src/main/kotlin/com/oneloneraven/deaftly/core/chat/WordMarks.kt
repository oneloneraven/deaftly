package com.oneloneraven.deaftly.core.chat

public fun Conversation.correctWord(
    messageId: Int,
    markStart: Int,
    replacement: String,
): Conversation {
    val message = requireNotNull(messages.getOrNull(messageId)) { "No message with id $messageId" }
    val mark = requireNotNull(message.marks.firstOrNull { it.start == markStart }) { "No marked word at $markStart" }
    require(replacement.isNotBlank()) { "A replacement must not be empty" }
    val heard = message.plainText.substring(mark.start, mark.end)
    val word = casedAt(message.plainText, mark.start, replacement)
    val content = FormattedText.of(message.spans).replace(mark.start, mark.end, word)
    val shift = word.length - (mark.end - mark.start)
    val corrected =
        WordMark(mark.start, mark.start + word.length, listOf(heard.lowercase()) + (mark.alternatives - replacement), corrected = true)
    val marks =
        message.marks.map {
            when {
                it === mark -> corrected
                it.start > mark.start -> it.copy(start = it.start + shift, end = it.end + shift)
                else -> it
            }
        }
    return copy(messages = messages.map { if (it.id == messageId) it.copy(spans = content.spans, marks = marks) else it })
}

public fun Conversation.keepWord(
    messageId: Int,
    markStart: Int,
): Conversation {
    val message = requireNotNull(messages.getOrNull(messageId)) { "No message with id $messageId" }
    val kept = message.marks.filterNot { it.start == markStart }
    return copy(messages = messages.map { if (it.id == messageId) it.copy(marks = kept) else it })
}

private val SENTENCE_END = charArrayOf('.', '!', '?')

// Transcripts are lowercase apart from what the formatter capitalises, so casing follows position, not the heard word.
public fun casedAt(
    text: String,
    start: Int,
    word: String,
): String {
    val before = text.substring(0, start).trimEnd()
    val pronoun = word == "i" || word.startsWith("i ") || word.startsWith("i'")
    val capital = pronoun || before.isEmpty() || before.last() in SENTENCE_END
    return if (capital) word.replaceFirstChar(Char::uppercaseChar) else word
}
