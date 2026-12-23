package com.oneloneraven.deaftly.ui.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.ui.decodeSaved
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val SETUP_KEY = "setup"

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

@Serializable
private data class SavedSetup(
    val step: SetupStep,
    val firstName: String,
    val lastName: String,
    val legalNameDiffers: Boolean,
    val legalName: String,
    val useFirstNameInChats: Boolean,
    val chatName: String?,
    val colour: ColourRole,
    val otherColour: ColourRole,
) {
    fun names() = PersonalNames(firstName, lastName, legalNameDiffers, legalName, useFirstNameInChats)

    fun profile() = ChatProfile(chatName, colour, otherColour)
}

private fun SetupState.Ready.toSaved() =
    SavedSetup(
        step = step,
        firstName = names.firstName,
        lastName = names.lastName,
        legalNameDiffers = names.legalNameDiffers,
        legalName = names.legalName,
        useFirstNameInChats = names.useFirstNameInChats,
        chatName = profile.name,
        colour = profile.colour,
        otherColour = profile.otherColour,
    )

class SetupViewModel(
    private val settings: SettingsRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val draft = MutableStateFlow<SetupState>(SetupState.Loading)
    val state: StateFlow<SetupState> = draft.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = decodeSaved(SavedSetup.serializer(), savedState[SETUP_KEY])
            draft.value =
                SetupState.Ready(
                    step = saved?.step ?: SetupStep.AboutYou,
                    names = saved?.names() ?: settings.personalNames.first(),
                    profile = saved?.profile() ?: settings.chatProfile.first(),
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

    private fun edit(change: (SetupState.Ready) -> SetupState.Ready) {
        val changed = change(draft.value as? SetupState.Ready ?: return)
        draft.value = changed
        savedState[SETUP_KEY] = Json.encodeToString(SavedSetup.serializer(), changed.toSaved())
    }
}
