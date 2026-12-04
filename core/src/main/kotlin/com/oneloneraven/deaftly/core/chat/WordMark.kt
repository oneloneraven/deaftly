package com.oneloneraven.deaftly.core.chat

public data class WordMark(
    val start: Int,
    val end: Int,
    val alternatives: List<String> = emptyList(),
    val corrected: Boolean = false,
) {
    init {
        require(start in 0 until end) { "A word mark must cover at least one character" }
    }
}
