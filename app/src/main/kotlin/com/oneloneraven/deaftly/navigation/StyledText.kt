package com.oneloneraven.deaftly.navigation

import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import kotlinx.serialization.Serializable

@Serializable
data class StyledText(
    val text: String = "",
    val ranges: List<StyledRange> = emptyList(),
)

@Serializable
data class StyledRange(
    val start: Int,
    val end: Int,
    val style: SpanStyle,
)

internal fun FormattedText.toStyled(): StyledText = StyledText(text, ranges.map { StyledRange(it.start, it.end, it.style) })

internal fun StyledText.toFormatted(): FormattedText =
    FormattedText(
        text,
        ranges.filter { it.start in 0 until it.end && it.end <= text.length }.map { StyleRange(it.start, it.end, it.style) },
    )
