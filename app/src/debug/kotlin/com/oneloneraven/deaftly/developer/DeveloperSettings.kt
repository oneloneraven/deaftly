package com.oneloneraven.deaftly.developer

import android.content.Context
import androidx.core.content.edit
import com.oneloneraven.deaftly.speech.SpeechTuning

internal class DeveloperSettings(
    context: Context,
) {
    private val preferences = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val defaults = SpeechTuning()

    fun tuning(): SpeechTuning =
        SpeechTuning(
            pauseSeconds = preferences.getFloat(PAUSE, defaults.pauseSeconds),
            primingSeconds = preferences.getFloat(PRIMING, defaults.primingSeconds),
        )

    fun save(tuning: SpeechTuning) {
        preferences.edit {
            putFloat(PAUSE, tuning.pauseSeconds)
            putFloat(PRIMING, tuning.primingSeconds)
        }
    }

    fun reset() {
        preferences.edit { clear() }
    }

    companion object {
        private const val FILE = "developer-settings"
        private const val PAUSE = "pause_seconds"
        private const val PRIMING = "priming_seconds"

        // Read by the session recorder so each recording notes the values it was made with.
        @Volatile
        var inUse: SpeechTuning? = null
    }
}
