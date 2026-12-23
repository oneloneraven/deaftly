package com.oneloneraven.deaftly.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SetupStep { AboutYou, Chats }

sealed interface SetupState {
    data object Loading : SetupState

    data class Ready(
        val step: SetupStep,
        val names: PersonalNames,
        val profile: ChatProfile,
        val sidesSwapped: Boolean,
    ) : SetupState
}

class SetupViewModel(
    private val settings: SettingsRepository,
) : ViewModel() {
    private val draft = MutableStateFlow<SetupState>(SetupState.Loading)
    val state: StateFlow<SetupState> = draft.asStateFlow()

    init {
        viewModelScope.launch {
            draft.value =
                SetupState.Ready(
                    step = SetupStep.AboutYou,
                    names = settings.personalNames.first(),
                    profile = settings.chatProfile.first(),
                    sidesSwapped = settings.chatSidesSwapped.first(),
                )
        }
    }

    fun changeNames(change: (PersonalNames) -> PersonalNames) = edit { it.copy(names = change(it.names)) }

    fun changeProfile(change: (ChatProfile) -> ChatProfile) = edit { it.copy(profile = change(it.profile)) }

    fun next() {
        val ready = draft.value as? SetupState.Ready ?: return
        viewModelScope.launch { settings.updatePersonalNames { ready.names } }
        edit { it.copy(step = SetupStep.Chats) }
    }

    fun back() = edit { it.copy(step = SetupStep.AboutYou) }

    fun finish(onDone: () -> Unit) {
        val ready = draft.value as? SetupState.Ready ?: return
        viewModelScope.launch {
            val saved = settings.updatePersonalNames { ready.names } && settings.updateChatProfile { ready.profile }
            if (saved) onDone()
        }
    }

    private fun edit(change: (SetupState.Ready) -> SetupState.Ready) =
        draft.update { current -> if (current is SetupState.Ready) change(current) else current }
}
