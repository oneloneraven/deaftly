package com.oneloneraven.deaftly.speech

import android.content.Context
import com.oneloneraven.deaftly.developer.DeveloperSettings

internal val speechTuning: (Context) -> SpeechTuning = { context ->
    DeveloperSettings(context).tuning().also { DeveloperSettings.inUse = it }
}
