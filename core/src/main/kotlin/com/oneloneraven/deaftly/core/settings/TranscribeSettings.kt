package com.oneloneraven.deaftly.core.settings

import com.oneloneraven.deaftly.core.marking.MarkingLevel

public data class TranscribeSettings(
    val markingLevel: MarkingLevel = MarkingLevel.Default,
    val keepScreenOn: Boolean = true,
    val hideFillerWords: Boolean = true,
)
