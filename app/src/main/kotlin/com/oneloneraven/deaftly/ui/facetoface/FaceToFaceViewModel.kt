package com.oneloneraven.deaftly.ui.facetoface

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.OpenChat
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.ui.conversation.ChatInsertions
import com.oneloneraven.deaftly.ui.conversation.startedWith
import com.oneloneraven.deaftly.ui.conversation.startingProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FaceToFaceState(
    val messages: List<FormattedText> = emptyList(),
    val draft: Composition = Composition(),
    val own: Participant? = null,
)

class FaceToFaceViewModel(
    private val settings: SettingsRepository,
    openChats: OpenChats,
    private val insertions: ChatInsertions = ChatInsertions(),
) : ViewModel() {
    val session = openChats.session(ChatScreenKind.FaceToFace)
    private val current = MutableStateFlow(session.resume()?.toState() ?: FaceToFaceState())

    val state: StateFlow<FaceToFaceState> = current

    init {
        viewModelScope.launch {
            val own = settings.startingProfile().startConversation().participantA
            current.update { it.copy(own = own) }
        }
        viewModelScope.launch {
            insertions.text.filterNotNull().collect { text ->
                updateDraft(current.value.draft.insert(text))
                insertions.consume()
            }
        }
    }

    fun updateDraft(draft: Composition) {
        current.update { it.copy(draft = draft) }
        session.update(current.value.toOpenChat(Conversation(Participant.defaultA(), Participant.defaultB())))
    }

    fun send() {
        val message =
            current.value.draft.content
                .trimmed()
        if (message.isBlank) return
        current.update { it.copy(messages = it.messages + message) }
        updateDraft(Composition())
    }

    suspend fun continueAsChat() {
        val conversation = settings.startingProfile().startConversation()
        val state = current.value
        session.continueSideBySide(state.copy(draft = Composition(state.draft.content.trimmed())).toOpenChat(conversation))
    }
}

private fun FaceToFaceState.toOpenChat(conversation: Conversation) =
    OpenChat(conversation.startedWith(messages), mapOf(ParticipantId.A to Draft(draft)))

private fun OpenChat.toState() =
    FaceToFaceState(
        messages = conversation.messages.map { FormattedText.of(it.spans) },
        draft = drafts[ParticipantId.A]?.composition ?: Composition(),
    )
