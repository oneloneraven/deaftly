package com.oneloneraven.deaftly.speech

import android.content.Context

internal val speechTuning: (Context) -> SpeechTuning = { SpeechTuning() }
