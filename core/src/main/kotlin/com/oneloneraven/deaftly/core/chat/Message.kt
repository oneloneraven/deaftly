package com.oneloneraven.deaftly.core.chat

public data class Quote(
    val messageId: Int?,
    val text: String,
)

public data class Message(
    val id: Int,
    val author: ParticipantId,
    val spans: List<Span>,
    val quote: Quote? = null,
    val transcribed: Boolean = false,
    val edited: Boolean = false,
    val marks: List<WordMark> = emptyList(),
) {
    public val plainText: String get() = RichText.plainText(spans)
}
