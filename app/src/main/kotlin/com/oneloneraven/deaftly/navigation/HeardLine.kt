package com.oneloneraven.deaftly.navigation

import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.ui.chat.Heard
import kotlinx.serialization.Serializable

@Serializable
data class HeardLine(
    val text: String,
    val marks: List<HeardMark> = emptyList(),
)

@Serializable
data class HeardMark(
    val start: Int,
    val end: Int,
    val alternatives: List<String> = emptyList(),
    val corrected: Boolean = false,
)

internal fun Heard.toLine(): HeardLine = HeardLine(text, marks.map { HeardMark(it.start, it.end, it.alternatives, it.corrected) })

internal fun HeardLine.toHeard(): Heard =
    Heard(
        text,
        marks
            .filter { it.start in 0 until it.end && it.end <= text.length }
            .map { WordMark(it.start, it.end, it.alternatives, it.corrected) },
    )
