package com.oneloneraven.deaftly.speech

import android.content.Context
import com.oneloneraven.deaftly.developer.DeveloperSettings

internal fun speechTuning(context: Context): SpeechTuning = DeveloperSettings(context).tuning().also { DeveloperSettings.inUse = it }
