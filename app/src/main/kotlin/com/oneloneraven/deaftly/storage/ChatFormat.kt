package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Message
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.Quote
import com.oneloneraven.deaftly.core.chat.Span
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.WordMark
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

internal const val CHAT_FORMAT_VERSION = 1

internal fun requireKnownChatVersion(version: Int) {
    require(version == CHAT_FORMAT_VERSION) { "Unsupported chat version $version" }
}

@Serializable
internal enum class ChatSideDto(
    val domain: ParticipantId,
) {
    @SerialName("A")
    User(ParticipantId.A),

    @SerialName("B")
    Other(ParticipantId.B),
}

@Serializable
internal enum class ChatColourDto(
    val domain: ColourRole,
) {
    @SerialName("Red")
    Red(ColourRole.Red),

    @SerialName("Orange")
    Orange(ColourRole.Orange),

    @SerialName("Gold")
    Gold(ColourRole.Gold),

    @SerialName("Green")
    Green(ColourRole.Green),

    @SerialName("Blue")
    Blue(ColourRole.Blue),

    @SerialName("Indigo")
    Indigo(ColourRole.Indigo),
}

@Serializable
internal enum class ChatStyleDto(
    val domain: SpanStyle,
) {
    @SerialName("Bold")
    Bold(SpanStyle.Bold),

    @SerialName("Italic")
    Italic(SpanStyle.Italic),

    @SerialName("Highlight")
    Highlight(SpanStyle.Highlight),
}

@Serializable
internal enum class ChatScreenDto(
    val domain: ChatScreenKind,
) {
    @SerialName("SideBySide")
    SideBySide(ChatScreenKind.SideBySide),

    @SerialName("FaceToFace")
    FaceToFace(ChatScreenKind.FaceToFace),

    @SerialName("Transcribe")
    Transcribe(ChatScreenKind.Transcribe),
}

@Serializable
internal data class ConversationDto(
    val a: ParticipantDto,
    val b: ParticipantDto,
    val turn: ChatSideDto,
    val messages: List<MessageDto>,
)

@Serializable
internal data class ParticipantDto(
    val colour: ChatColourDto,
    val name: String? = null,
)

@Serializable
internal data class MessageDto(
    val author: ChatSideDto,
    val spans: List<SpanDto>,
    val quoteId: Int? = null,
    val quoteText: String? = null,
    val voiceTyped: Boolean = false,
    val edited: Boolean = false,
    val marks: List<MarkDto> = emptyList(),
)

@Serializable
internal data class MarkDto(
    val start: Int,
    val end: Int,
    val alternatives: List<String> = emptyList(),
    val corrected: Boolean = false,
)

@Serializable
internal data class SpanDto(
    val text: String,
    val styles: Set<ChatStyleDto> = emptySet(),
)

internal fun ParticipantId.toSideDto() = ChatSideDto.entries.first { it.domain == this }

internal fun ChatScreenKind.toDto() = ChatScreenDto.entries.first { it.domain == this }

internal fun ColourRole.toChatDto() = ChatColourDto.entries.first { it.domain == this }

internal fun SpanStyle.toDto() = ChatStyleDto.entries.first { it.domain == this }

internal fun Conversation.toDto() =
    ConversationDto(
        a = participantA.toDto(),
        b = participantB.toDto(),
        turn = turn.toSideDto(),
        messages = messages.map { it.toDto() },
    )

internal fun ConversationDto.toDomain() =
    Conversation(
        participantA = Participant(ParticipantId.A, a.colour.domain, a.name),
        participantB = Participant(ParticipantId.B, b.colour.domain, b.name),
        messages = messages.mapIndexed { index, message -> message.toDomain(index) },
        turn = turn.domain,
    )

private fun Participant.toDto() = ParticipantDto(colour.toChatDto(), name)

private fun Message.toDto() =
    MessageDto(
        author = author.toSideDto(),
        spans = spans.map { span -> SpanDto(span.text, span.styles.map { it.toDto() }.toSet()) },
        quoteId = quote?.messageId,
        quoteText = quote?.text,
        voiceTyped = transcribed,
        edited = edited,
        marks = marks.map { MarkDto(it.start, it.end, it.alternatives, it.corrected) },
    )

private fun MessageDto.toDomain(id: Int): Message {
    val length = spans.sumOf { it.text.length }
    return Message(
        id = id,
        author = author.domain,
        spans = spans.map { span -> Span(span.text, span.styles.map { it.domain }.toSet()) },
        quote = quoteText?.let { Quote(quoteId, it) },
        transcribed = voiceTyped,
        edited = edited,
        marks =
            marks
                .filter { it.start in 0 until it.end && it.end <= length }
                .map { WordMark(it.start, it.end, it.alternatives, it.corrected) },
    )
}
