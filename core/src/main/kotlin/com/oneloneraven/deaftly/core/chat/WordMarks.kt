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
        WordMark(
            mark.start,
            mark.start + word.length,
            listOf(uncasedAt(message.plainText, mark.start, heard)) + (mark.alternatives - replacement),
            corrected = true,
        )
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

// The first word's capital follows its position; any other capital belongs to the word itself.
public fun casedAt(
    text: String,
    start: Int,
    word: String,
): String {
    val pronoun = word == "i" || word.startsWith("i ") || word.startsWith("i'")
    val ownCapitals = word.substringBefore(' ').any(Char::isUpperCase)
    return if (pronoun || (startsSentence(text, start) && !ownCapitals)) word.replaceFirstChar(Char::uppercaseChar) else word
}

private fun uncasedAt(
    text: String,
    start: Int,
    heard: String,
): String {
    val onlyFirstIsCapital = heard.substringBefore(' ').drop(1).none(Char::isUpperCase)
    return if (startsSentence(text, start) && onlyFirstIsCapital) heard.replaceFirstChar(Char::lowercaseChar) else heard
}

private fun startsSentence(
    text: String,
    start: Int,
): Boolean {
    val before = text.substring(0, start).trimEnd()
    return before.isEmpty() || before.last() in SENTENCE_END
}
