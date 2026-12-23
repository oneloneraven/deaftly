package com.oneloneraven.deaftly.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.core.settings.VoiceTypingSettings
import com.oneloneraven.deaftly.ui.WhileShown
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class VoiceTypingSettingsViewModel(
    private val settings: SettingsRepository,
) : ViewModel() {
    val state: StateFlow<VoiceTypingSettings?> =
        settings.voiceTyping.stateIn(viewModelScope, WhileShown, null)

    fun setLevel(level: MarkingLevel) {
        viewModelScope.launch { settings.updateVoiceTyping { it.copy(markingLevel = level) } }
    }

    fun setKeepScreenOn(keep: Boolean) {
        viewModelScope.launch { settings.updateVoiceTyping { it.copy(keepScreenOn = keep) } }
    }

    fun setHideFillerWords(hide: Boolean) {
        viewModelScope.launch { settings.updateVoiceTyping { it.copy(hideFillerWords = hide) } }
    }
}
