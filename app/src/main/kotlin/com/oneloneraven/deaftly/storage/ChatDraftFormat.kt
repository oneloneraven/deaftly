package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.Editing
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Quote
import com.oneloneraven.deaftly.core.chat.StyleRange
import kotlinx.serialization.Serializable

@Serializable
internal data class ChatDraftDto(
    val text: String = "",
    val ranges: List<ChatRangeDto> = emptyList(),
    val selectionStart: Int = 0,
    val selectionEnd: Int = 0,
    val typing: Set<ChatStyleDto>? = null,
    val quoteId: Int? = null,
    val quoteText: String? = null,
    val editingId: Int? = null,
    val resume: ChatDraftDto? = null,
)

@Serializable
internal data class ChatRangeDto(
    val start: Int,
    val end: Int,
    val style: ChatStyleDto,
)

internal fun Draft.toDto(): ChatDraftDto =
    ChatDraftDto(
        text = composition.text,
        ranges = composition.content.ranges.map { ChatRangeDto(it.start, it.end, it.style.toDto()) },
        selectionStart = composition.selectionStart,
        selectionEnd = composition.selectionEnd,
        typing = composition.typing?.map { it.toDto() }?.toSet(),
        quoteId = quote?.messageId,
        quoteText = quote?.text,
        editingId = editing?.messageId,
        resume = editing?.resume?.toDto(),
    )

internal fun ChatDraftDto.toDomain(): Draft {
    val content = FormattedText(text, ranges.map { StyleRange(it.start, it.end, it.style.domain) })
    return Draft(
        composition = Composition(content, selectionStart, selectionEnd, typing?.map { it.domain }?.toSet()),
        quote = quoteText?.let { Quote(quoteId, it) },
        editing = editingId?.let { id -> resume?.let { Editing(id, it.toDomain()) } },
    )
}
