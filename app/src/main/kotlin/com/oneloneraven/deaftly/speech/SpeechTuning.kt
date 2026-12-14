package com.oneloneraven.deaftly.speech

import com.oneloneraven.deaftly.core.speech.PRIMING_SECONDS

internal data class SpeechTuning(
    val pauseSeconds: Float = PAUSE_SECONDS,
    val primingSeconds: Float = PRIMING_SECONDS,
)
