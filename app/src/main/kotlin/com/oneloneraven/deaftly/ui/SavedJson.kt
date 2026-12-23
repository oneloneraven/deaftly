package com.oneloneraven.deaftly.ui

import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.json.Json

// Saved state can come from another version of the app, so what can't be read counts as nothing saved.
internal fun <T : Any> decodeSaved(
    serializer: DeserializationStrategy<T>,
    encoded: String?,
): T? =
    try {
        encoded?.let { Json.decodeFromString(serializer, it) }
    } catch (_: IllegalArgumentException) {
        null
    }
