package com.oneloneraven.deaftly.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L

class MarkingSettingsViewModel(
    private val settings: SettingsRepository,
) : ViewModel() {
    val level: StateFlow<MarkingLevel?> =
        settings.markingLevel.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun setLevel(level: MarkingLevel) {
        viewModelScope.launch { settings.setMarkingLevel(level) }
    }
}
