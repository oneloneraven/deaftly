package com.oneloneraven.deaftly.core.chat

public data class Conversation(
    val participantA: Participant,
    val participantB: Participant,
    val messages: List<Message> = emptyList(),
    val turn: ParticipantId = ParticipantId.A,
) {
    init {
        require(participantA.id == ParticipantId.A) { "participantA must have id A" }
        require(participantB.id == ParticipantId.B) { "participantB must have id B" }
        require(messages.withIndex().all { (index, message) -> message.id == index }) {
            "Message ids must match their position in the conversation"
        }
    }

    public val activeParticipant: Participant get() = participant(turn)

    public fun participant(id: ParticipantId): Participant =
        when (id) {
            ParticipantId.A -> participantA
            ParticipantId.B -> participantB
        }

    public fun withParticipant(participant: Participant): Conversation =
        when (participant.id) {
            ParticipantId.A -> copy(participantA = participant)
            ParticipantId.B -> copy(participantB = participant)
        }

    public fun withTurn(turn: ParticipantId): Conversation = copy(turn = turn)

    public fun switchTurn(): Conversation = withTurn(if (turn == ParticipantId.A) ParticipantId.B else ParticipantId.A)

    public fun quote(
        messageId: Int,
        excerpt: String? = null,
    ): Quote {
        val message = requireNotNull(messages.getOrNull(messageId)) { "No message with id $messageId" }
        return Quote(message.id, excerpt?.takeIf { it.isNotBlank() } ?: message.plainText)
    }

    public fun append(
        spans: List<Span>,
        quote: Quote? = null,
    ): Conversation {
        require(spans.isNotEmpty()) { "A message must not be empty" }
        require(quote?.messageId == null || quote.messageId in messages.indices) { "No message with id ${quote?.messageId}" }
        val message = Message(messages.size, turn, spans, quote)
        return copy(messages = messages + message)
    }

    public fun appendVoiceTyped(
        text: String,
        marks: List<WordMark> = emptyList(),
    ): Conversation {
        require(text.isNotBlank()) { "A message must not be empty" }
        val trimmed = text.trim()
        val leading = text.length - text.trimStart().length
        val kept =
            marks.map { it.copy(start = it.start - leading, end = it.end - leading) }.filter {
                it.start >= 0 &&
                    it.end <= trimmed.length
            }
        val message = Message(messages.size, ParticipantId.B, RichText.spans(trimmed), voiceTyped = true, marks = kept)
        return copy(messages = messages + message)
    }

    public fun correctWord(
        messageId: Int,
        markStart: Int,
        replacement: String,
    ): Conversation {
        val message = requireNotNull(messages.getOrNull(messageId)) { "No message with id $messageId" }
        val mark = requireNotNull(message.marks.firstOrNull { it.start == markStart }) { "No marked word at $markStart" }
        require(replacement.isNotBlank()) { "A replacement must not be empty" }
        val heard = message.plainText.substring(mark.start, mark.end)
        val word = if (heard.first().isUpperCase()) replacement.replaceFirstChar(Char::uppercaseChar) else replacement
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

    public fun replaceMessage(
        id: Int,
        spans: List<Span>,
        quote: Quote?,
    ): Conversation {
        val existing = requireNotNull(messages.getOrNull(id)) { "No message with id $id" }
        require(spans.isNotEmpty()) { "A message must not be empty" }
        require(quote?.messageId == null || (quote.messageId in messages.indices && quote.messageId != id)) {
            "No message with id ${quote?.messageId} to quote"
        }
        return copy(
            messages =
                messages.map {
                    if (it.id ==
                        id
                    ) {
                        existing.copy(spans = spans, quote = quote, edited = true, marks = emptyList())
                    } else {
                        it
                    }
                },
        )
    }

    public fun deleteMessage(id: Int): Conversation {
        if (id !in messages.indices) return this
        val kept =
            messages.filterNot { it.id == id }.mapIndexed { index, message ->
                message.copy(id = index, quote = message.quote?.let { reindexed(it, id) })
            }
        return copy(messages = kept)
    }

    private fun reindexed(
        quote: Quote,
        deletedId: Int,
    ): Quote =
        when (val quoted = quote.messageId) {
            null -> quote
            deletedId -> quote.copy(messageId = null)
            else -> if (quoted < deletedId) quote else quote.copy(messageId = quoted - 1)
        }
}
