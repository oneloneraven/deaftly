package com.oneloneraven.deaftly.ui.chat

import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.Editing
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Quote
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class DraftDto(
    val text: String = "",
    val ranges: List<RangeDto> = emptyList(),
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val typing: Set<SpanStyle>? = null,
    val quoteId: Int? = null,
    val quoteText: String? = null,
    val editingId: Int? = null,
    val resume: DraftDto? = null,
)

@Serializable
private data class RangeDto(
    val start: Int,
    val end: Int,
    val style: SpanStyle,
)

internal object ChatCodec {
    private val json = Json { ignoreUnknownKeys = true }

    fun encodeDraft(draft: Draft): String = json.encodeToString(DraftDto.serializer(), draft.toDto())

    fun decodeDraft(encoded: String?): Draft =
        encoded?.let { runCatching { json.decodeFromString(DraftDto.serializer(), it).toDomain() }.getOrNull() } ?: Draft()
}

private fun Draft.toDto(): DraftDto =
    DraftDto(
        text = composition.text,
        ranges = composition.content.ranges.map { RangeDto(it.start, it.end, it.style) },
        selectionStart = composition.selectionStart,
        selectionEnd = composition.selectionEnd,
        typing = composition.typing,
        quoteId = quote?.messageId,
        quoteText = quote?.text,
        editingId = editing?.messageId,
        resume = editing?.resume?.toDto(),
    )

private fun DraftDto.toDomain(): Draft {
    val content = FormattedText(text, ranges.map { range -> StyleRange(range.start, range.end, range.style) })
    return Draft(
        composition = Composition(content, selectionStart, selectionEnd, typing),
        quote = quoteText?.let { Quote(quoteId, it) },
        editing = editingId?.let { id -> resume?.let { Editing(id, it.toDomain()) } },
    )
}
