package com.oneloneraven.deaftly.ui.firstrun

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.ui.chat.PARTICIPANT_NAME_MAX_LENGTH
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FirstRunState(
    val name: String = "",
    val colour: ColourRole = ColourRole.Indigo,
)

class FirstRunViewModel(
    private val settings: SettingsRepository,
) : ViewModel() {
    private val draft = MutableStateFlow(FirstRunState())
    val state: StateFlow<FirstRunState> = draft.asStateFlow()

    fun setName(name: String) = draft.update { it.copy(name = name.take(PARTICIPANT_NAME_MAX_LENGTH)) }

    fun setColour(colour: ColourRole) = draft.update { it.copy(colour = colour) }

    fun getStarted(onDone: () -> Unit) {
        val chosen = draft.value
        viewModelScope.launch {
            settings.updateChatProfile { it.copy(name = chosen.name.trim().takeIf { name -> name.isNotEmpty() }, colour = chosen.colour) }
            settings.setFirstRunDone()
            onDone()
        }
    }
}
