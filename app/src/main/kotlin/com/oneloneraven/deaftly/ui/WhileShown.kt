package com.oneloneraven.deaftly.ui

import kotlinx.coroutines.flow.SharingStarted

private const val STOP_TIMEOUT_MILLIS = 5_000L

// Outlasts turning the phone, so a screen doesn't load twice.
internal val WhileShown = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS)
