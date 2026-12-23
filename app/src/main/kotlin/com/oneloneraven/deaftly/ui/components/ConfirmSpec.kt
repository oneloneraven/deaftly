package com.oneloneraven.deaftly.ui.components

data class ConfirmSpec(
    val title: String,
    val text: String,
    val confirm: String,
    val dismiss: String,
    val destructive: Boolean = false,
)
