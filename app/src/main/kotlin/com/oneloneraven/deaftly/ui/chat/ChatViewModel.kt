package com.oneloneraven.deaftly.ui.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.core.settings.withChatName
import com.oneloneraven.deaftly.core.speech.AudioSource
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.storage.OpenChat
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L
private const val DRAFT_A_KEY = "draft_a"
private const val DRAFT_B_KEY = "draft_b"
private const val LISTENING_STARTED_KEY = "listening_started"

data class ChatOpening(
    val messages: List<FormattedText> = emptyList(),
    val savedChatId: String? = null,
    val listening: Boolean = false,
)

sealed interface ChatUiState {
    data object Loading : ChatUiState

    data class Ready(
        val conversation: Conversation,
        val textSize: ChatTextSize,
        val sidesSwapped: Boolean,
        val drafts: Map<ParticipantId, Draft>,
        val firstNameInChats: String? = null,
        val kept: Boolean = false,
        val voice: VoiceTypingState = VoiceTypingState(),
        val keepScreenOn: Boolean = false,
    ) : ChatUiState {
        val draft: Draft get() = drafts[conversation.turn] ?: Draft()
    }
}

class ChatViewModel(
    private val settings: SettingsRepository,
    private val savedState: SavedStateHandle,
    private val opening: ChatOpening = ChatOpening(),
    private val insertions: ChatInsertions = ChatInsertions(),
    stores: ChatStores,
    createSpeechRecogniser: () -> SpeechRecogniser,
    audio: AudioSource,
    speechWork: CoroutineDispatcher = Dispatchers.Default,
    markTranscript: (SpeechEvent.Utterance) -> List<WordMark> = { emptyList() },
    trace: (String, Map<String, Any>) -> Unit = { _, _ -> },
) : ViewModel() {
    val session = stores.open.session(ChatScreenKind.SideBySide)
    private val resumed = if (opening.savedChatId == null) session.resume() else null
    private val conversation = MutableStateFlow(resumed?.conversation)
    private var reopened = false
    val display = ChatDisplay(settings, viewModelScope)
    val drafts = ChatDrafts(resumed?.drafts ?: savedState.drafts(), ::persist) { conversation.value?.turn }
    val keeper = ChatKeeper(stores.kept, savedState, stores.writeScope)
    val save = ChatSave(stores.writeScope, session::end) { conversation.value?.let { keeper.keep(it) } == true }
    val voice =
        VoiceTyping(
            savedState,
            viewModelScope,
            speechWork,
            createSpeechRecogniser,
            audio,
            markTranscript,
            { trace(it, emptyMap()) },
        ) { heard ->
            change { it.appendVoiceTyped(heard.text, heard.marks) }
        }
    val people = ChatPeople(settings, viewModelScope, ::change) { conversation.value }
    val words = WordChecks(::change, { conversation.value }, trace)
    val dedede = DededeCheat()
    private val listeningAllowed = MutableStateFlow(false to false)

    val latestConversation: Conversation? get() = conversation.value

    val state: StateFlow<ChatUiState> =
        combine(
            combine(conversation, keeper.keptId, voice.state, settings.voiceTyping) { chat, id, speech, voiceTyping ->
                Live(chat, id != null, speech, speech.listening && voiceTyping.keepScreenOn)
            },
            display.textSize,
            display.sidesSwapped,
            drafts.all,
            settings.personalNames,
        ) { live, textSize, swapped, drafts, names ->
            val conversation = live.conversation
            if (conversation == null) {
                ChatUiState.Loading
            } else {
                val firstName = names.chatName?.takeIf { it == conversation.participantA.name }
                ChatUiState.Ready(conversation, textSize, swapped, drafts, firstName, live.kept, live.voice, live.keepScreenOn)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ChatUiState.Loading)

    init {
        addCloseable(voice)
        viewModelScope.launch {
            combine(
                conversation.map { it?.turn == ParticipantId.B }.distinctUntilChanged(),
                listeningAllowed,
            ) { onB, (foreground, permitted) ->
                onB && foreground && permitted
            }.collect(voice::update)
        }
        viewModelScope.launch {
            insertions.text.filterNotNull().collect {
                drafts.insertText(it)
                insertions.consume()
            }
        }
        viewModelScope.launch {
            if (conversation.value == null) {
                val saved = opening.savedChatId?.let { keeper.open(it) }
                val started = saved ?: settings.startingProfile().startConversation().startedWith(opening.messages)
                if (conversation.compareAndSet(null, started)) {
                    reopened = saved != null
                    persist()
                }
            }
        }
        if (opening.listening && savedState.get<Boolean>(LISTENING_STARTED_KEY) == null) {
            savedState[LISTENING_STARTED_KEY] = true
            voice.turnOn()
        }
    }

    fun selectTurn(id: ParticipantId) {
        change { it.withTurn(id) }
    }

    fun quote(
        messageId: Int,
        excerpt: String? = null,
    ) {
        val current = conversation.value ?: return
        if (messageId in current.messages.indices && !drafts.isEditing(current.turn, messageId)) {
            drafts.setQuote(current.quote(messageId, excerpt))
        }
    }

    fun deleteMessage(messageId: Int) {
        val current = conversation.value ?: return
        if (messageId !in current.messages.indices) return
        change { it.deleteMessage(messageId) }
        drafts.afterDeleting(messageId)
    }

    fun setListeningAllowed(
        foreground: Boolean,
        permitted: Boolean,
    ) {
        listeningAllowed.value = foreground to permitted
    }

    fun startEdit(messageId: Int) {
        val current = conversation.value ?: return
        val message =
            current.messages.getOrNull(messageId)?.takeIf { it.author == current.turn && !drafts.isEditing(current.turn, messageId) }
                ?: return
        voice.turnOff()
        drafts.startEdit(current.turn, message)
    }

    fun send() {
        val current = conversation.value
        val draft = current?.let { drafts.all.value[it.turn] }
        if (draft != null && draft.editing == null && dedede.claims(draft.text)) {
            drafts.clear()
            voice.turnOff()
            dedede.start()
        } else if (draft != null && !draft.composition.isBlank) {
            val spans =
                draft.composition.content
                    .trimmed()
                    .spans
            val editing = draft.editing
            change { if (editing == null) it.append(spans, draft.quote) else it.replaceMessage(editing.messageId, spans, draft.quote) }
            drafts.clear()
        }
    }

    private fun change(transform: (Conversation) -> Conversation) {
        conversation.updateAndGet { current -> current?.let(transform) }?.let(keeper::persist)
        persist()
    }

    // A reopened chat saves itself to its own file, so only its drafts are left to look after.
    private fun persist() {
        val chat = conversation.value ?: return
        if (reopened) savedState.saveDrafts(drafts.all.value) else session.update(OpenChat(chat, drafts.all.value))
    }
}

internal suspend fun SettingsRepository.startingProfile(): ChatProfile = chatProfile.first().withChatName(personalNames.first())

internal fun Conversation.startedWith(
    messages: List<FormattedText> = emptyList(),
    heard: List<Heard> = emptyList(),
): Conversation {
    val sent = messages.map { it.trimmed() }.filterNot { it.isBlank }
    val said = heard.filter { it.text.isNotBlank() }
    if (sent.isEmpty() && said.isEmpty()) return this
    val withSent = sent.fold(this) { chat, text -> chat.append(text.spans) }
    return said.fold(withSent.withTurn(ParticipantId.B)) { chat, next -> chat.appendVoiceTyped(next.text, next.marks) }
}

private fun SavedStateHandle.drafts(): Map<ParticipantId, Draft> =
    mapOf(
        ParticipantId.A to ChatCodec.decodeDraft(this[DRAFT_A_KEY]),
        ParticipantId.B to ChatCodec.decodeDraft(this[DRAFT_B_KEY]),
    )

private fun SavedStateHandle.saveDrafts(drafts: Map<ParticipantId, Draft>) {
    this[DRAFT_A_KEY] = ChatCodec.encodeDraft(drafts.getValue(ParticipantId.A))
    this[DRAFT_B_KEY] = ChatCodec.encodeDraft(drafts.getValue(ParticipantId.B))
}

private data class Live(
    val conversation: Conversation?,
    val kept: Boolean,
    val voice: VoiceTypingState,
    val keepScreenOn: Boolean,
)
