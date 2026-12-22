package com.oneloneraven.deaftly.ui.facetoface

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.navigation.StyledText
import com.oneloneraven.deaftly.navigation.toFormatted
import com.oneloneraven.deaftly.navigation.toStyled
import com.oneloneraven.deaftly.ui.chat.ChatCodec
import com.oneloneraven.deaftly.ui.chat.ChatInsertions
import com.oneloneraven.deaftly.ui.chat.Draft
import com.oneloneraven.deaftly.ui.chat.startingProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private const val MESSAGES_KEY = "messages"
private const val DRAFT_KEY = "draft"
private val messagesSerializer = ListSerializer(StyledText.serializer())

data class FaceToFaceState(
    val messages: List<FormattedText> = emptyList(),
    val draft: Composition = Composition(),
    val own: Participant? = null,
)

class FaceToFaceViewModel(
    private val settings: SettingsRepository,
    private val savedState: SavedStateHandle,
    private val insertions: ChatInsertions = ChatInsertions(),
) : ViewModel() {
    private val current =
        MutableStateFlow(
            FaceToFaceState(
                messages = savedState.messages(),
                draft = ChatCodec.decodeDraft(savedState[DRAFT_KEY]).composition,
            ),
        )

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
        savedState[DRAFT_KEY] = ChatCodec.encodeDraft(Draft(draft))
    }

    fun send() {
        val message =
            current.value.draft.content
                .trimmed()
        if (message.isBlank) return
        current.update { it.copy(messages = it.messages + message) }
        savedState[MESSAGES_KEY] = Json.encodeToString(messagesSerializer, current.value.messages.map { it.toStyled() })
        updateDraft(Composition())
    }

    fun continueAsChat(): Route.Chat =
        Route.Chat(
            messages = current.value.messages.map { it.toStyled() },
            draft =
                current.value.draft.content
                    .trimmed()
                    .toStyled(),
        )
}

private fun SavedStateHandle.messages(): List<FormattedText> =
    get<String>(MESSAGES_KEY)?.let { Json.decodeFromString(messagesSerializer, it) }.orEmpty().map { it.toFormatted() }
