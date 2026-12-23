package com.oneloneraven.deaftly.ui.transcribe

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.chat.correctWord
import com.oneloneraven.deaftly.core.chat.keepWord
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.core.speech.AudioSource
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.storage.OpenChat
import com.oneloneraven.deaftly.ui.conversation.ChatKeeper
import com.oneloneraven.deaftly.ui.conversation.ChatSave
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.VoiceTyping
import com.oneloneraven.deaftly.ui.conversation.VoiceTypingState
import com.oneloneraven.deaftly.ui.conversation.correction
import com.oneloneraven.deaftly.ui.conversation.startedWith
import com.oneloneraven.deaftly.ui.conversation.startingProfile
import com.oneloneraven.deaftly.ui.conversation.toggle
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val STARTED_KEY = "listen_started"

data class TranscribeUiState(
    val heard: List<Heard> = emptyList(),
    val voice: VoiceTypingState = VoiceTypingState(),
    val textSize: ChatTextSize = ChatTextSize.Default,
    val bannerFacesThem: Boolean = true,
    val bannerHidden: Boolean = false,
    val keepScreenOn: Boolean = false,
)

class TranscribeViewModel(
    private val settings: SettingsRepository,
    private val savedState: SavedStateHandle,
    createSpeechRecogniser: () -> SpeechRecogniser,
    audio: AudioSource,
    stores: ChatStores,
    speechWork: CoroutineDispatcher = Dispatchers.Default,
    markTranscript: (SpeechEvent.Utterance) -> List<WordMark> = { emptyList() },
    private val trace: (String, Map<String, Any>) -> Unit = { _, _ -> },
) : ViewModel() {
    val session = stores.open.session(ChatScreenKind.Transcribe)

    // What they said is kept as their voice-typed messages, so it corrects and carries into a chat like Side by side.
    private val transcript =
        MutableStateFlow(session.resume()?.conversation ?: Conversation(Participant.defaultA(), Participant.defaultB()))
    private val keeper = ChatKeeper(stores.kept, savedState, stores.writeScope)

    // Saved chats are mostly opened to read or reply, so this one opens on the user's turn.
    val save = ChatSave(stores.writeScope, session::end) { keeper.keep(asChat().withTurn(ParticipantId.A)) }
    private val heard = transcript.map { chat -> chat.messages.map { Heard(it.plainText, it.marks) } }

    val voice =
        VoiceTyping(
            savedState,
            viewModelScope,
            speechWork,
            createSpeechRecogniser,
            audio,
            markTranscript,
            { trace(it, emptyMap()) },
        ) { said ->
            change { it.appendVoiceTyped(said.text, said.marks) }
        }

    val state: StateFlow<TranscribeUiState> =
        combine(heard, voice.state, settings.chatTextSize, settings.transcribeBanner, settings.voiceTyping) {
            heard,
            voice,
            size,
            banner,
            voiceTyping,
            ->
            TranscribeUiState(
                heard,
                voice,
                size,
                banner.facesThem,
                banner.hidden,
                keepScreenOn =
                    voice.listening && voiceTyping.keepScreenOn,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TranscribeUiState())

    init {
        addCloseable(voice)
        if (savedState.get<Boolean>(STARTED_KEY) == null) {
            savedState[STARTED_KEY] = true
            voice.turnOn()
        }
    }

    val isEmpty: Boolean get() =
        transcript.value.messages
            .isEmpty() &&
            voice.state.value.live
                .isBlank()

    fun setListeningAllowed(allowed: Boolean) {
        voice.update(canListen = allowed)
    }

    fun toggleListening() {
        voice.toggle()
    }

    fun flipBanner() {
        viewModelScope.launch { settings.updateTranscribeBanner { it.copy(facesThem = !it.facesThem) } }
    }

    fun toggleBanner() {
        viewModelScope.launch { settings.updateTranscribeBanner { it.copy(hidden = !it.hidden) } }
    }

    fun correctWord(
        messageId: Int,
        start: Int,
        word: String,
    ) {
        transcript.value.correction(messageId, start, word)?.let { trace("corrected", it) }
        change { it.correctWord(messageId, start, word) }
    }

    fun keepWord(
        messageId: Int,
        start: Int,
    ) {
        transcript.value.correction(messageId, start, null)?.let { trace("kept", it) }
        change { it.keepWord(messageId, start) }
    }

    suspend fun continueAsChat() {
        session.continueSideBySide(OpenChat(asChat()))
        voice.close()
    }

    private suspend fun asChat(): Conversation {
        val live =
            voice.state.value.live
                .trim()
        val said = transcript.value.messages.map { Heard(it.plainText, it.marks) }
        val heard = if (live.isEmpty()) said else said + Heard(live)
        return settings.startingProfile().startConversation().startedWith(heard = heard)
    }

    private fun change(transform: (Conversation) -> Conversation) {
        session.update(OpenChat(transcript.updateAndGet(transform)))
    }
}
