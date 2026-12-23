package com.oneloneraven.deaftly.core.chat

public data class Draft(
    val composition: Composition = Composition(),
    val quote: Quote? = null,
    val editing: Editing? = null,
) {
    val text: String get() = composition.text
}

public data class Editing(
    val messageId: Int,
    val resume: Draft,
)
