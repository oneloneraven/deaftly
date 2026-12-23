package com.oneloneraven.deaftly.ui.chat

import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ChatPeople internal constructor(
    private val settings: SettingsRepository,
    private val scope: CoroutineScope,
    private val change: ((Conversation) -> Conversation) -> Unit,
    private val current: () -> Conversation?,
) {
    fun update(participant: Participant) {
        change { it.withParticipant(participant) }
    }

    fun rememberOwnDefaults() {
        val own = current()?.participantA ?: return
        scope.launch {
            val usingFirstName =
                settings.personalNames
                    .first()
                    .chatName
                    ?.let { it == own.name } == true
            settings.updateChatProfile { it.copy(name = if (usingFirstName) it.name else own.name, colour = own.colour) }
        }
    }

    fun useDifferentName() {
        scope.launch {
            val stored = settings.chatProfile.first().name
            change { it.withParticipant(it.participantA.copy(name = stored)) }
            settings.updatePersonalNames { it.copy(useFirstNameInChats = false) }
        }
    }
}
