package com.oneloneraven.deaftly.ui.chat

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.ui.components.KeepScreenOn
import com.oneloneraven.deaftly.ui.conversation.ChatNotice
import com.oneloneraven.deaftly.ui.conversation.Composer
import com.oneloneraven.deaftly.ui.conversation.ComposerActions
import com.oneloneraven.deaftly.ui.conversation.EntryLayout
import com.oneloneraven.deaftly.ui.conversation.KeepChatDialog
import com.oneloneraven.deaftly.ui.conversation.MessageActions
import com.oneloneraven.deaftly.ui.conversation.MessageList
import com.oneloneraven.deaftly.ui.conversation.TransientNotice
import com.oneloneraven.deaftly.ui.conversation.VoicePermissionPrompt
import com.oneloneraven.deaftly.ui.conversation.entryGap
import com.oneloneraven.deaftly.ui.conversation.isOnRight
import com.oneloneraven.deaftly.ui.conversation.toggle
import com.oneloneraven.deaftly.ui.permissions.PermissionAccess
import com.oneloneraven.deaftly.ui.permissions.RuntimePermission
import com.oneloneraven.deaftly.ui.permissions.rememberMicrophonePermission
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onEnd: () -> Unit,
    onInsertTemplate: () -> Unit,
    exit: ChatExit = ChatExit.End,
    onOpenTranscribeSettings: () -> Unit = {},
    microphone: RuntimePermission = rememberMicrophonePermission(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val current = state) {
        ChatUiState.Loading -> {
            Surface(modifier = Modifier.fillMaxSize()) {}
        }

        is ChatUiState.Ready -> {
            ChatContent(
                current,
                viewModel,
                microphone,
                ChatRoutes(onEnd, exit, onInsertTemplate, onOpenTranscribeSettings),
            )
        }
    }
}

@Composable
private fun ChatContent(
    current: ChatUiState.Ready,
    viewModel: ChatViewModel,
    microphone: RuntimePermission,
    routes: ChatRoutes,
) {
    val onEnd = {
        viewModel.session.end()
        routes.onEnd()
    }
    KeepScreenOn(current.keepScreenOn)
    var editingParticipants by rememberSaveable { mutableStateOf(false) }
    var confirmingEnd by rememberSaveable { mutableStateOf(false) }
    val requestEnd = {
        viewModel.voice.stop()
        when {
            current.kept -> {
                onEnd()
            }

            viewModel.latestConversation?.messages.isNullOrEmpty() -> {
                onEnd()
            }

            else -> {
                confirmingEnd = true
            }
        }
    }
    BackHandler(onBack = requestEnd)
    SidesChat(
        current,
        viewModel,
        rememberComposerActions(viewModel, routes.onInsertTemplate),
        microphone,
        ChatHeaderActions(
            onEnd = requestEnd,
            onEditParticipants = { editingParticipants = true },
            onSetTextSize = viewModel.display::setTextSize,
            onSwitchSides = viewModel.display::switchSides,
            exit = if (current.kept) routes.exit else ChatExit.End,
        ),
    )
    if (editingParticipants) {
        EditParticipants(current, viewModel, routes.onOpenTranscribeSettings) { editingParticipants = false }
    }
    if (confirmingEnd) {
        KeepChatDialog(
            save = viewModel.save,
            onEnd = {
                confirmingEnd = false
                onEnd()
            },
            onKeepChatting = {
                confirmingEnd = false
                viewModel.voice.update()
            },
        )
    }
}

@Composable
private fun EditParticipants(
    current: ChatUiState.Ready,
    viewModel: ChatViewModel,
    onOpenTranscribeSettings: () -> Unit,
    onClose: () -> Unit,
) {
    val done = {
        viewModel.people.rememberOwnDefaults()
        onClose()
    }
    ParticipantsSheet(
        conversation = current.conversation,
        firstNameInChats = current.firstNameInChats,
        onUseDifferentName = viewModel.people::useDifferentName,
        onChange = viewModel.people::update,
        onOpenTranscribeSettings = {
            done()
            onOpenTranscribeSettings()
        },
        onDone = done,
    )
}

private class ChatRoutes(
    val onEnd: () -> Unit,
    val exit: ChatExit,
    val onInsertTemplate: () -> Unit,
    val onOpenTranscribeSettings: () -> Unit,
)

@Composable
private fun SidesChat(
    current: ChatUiState.Ready,
    viewModel: ChatViewModel,
    baseActions: ComposerActions,
    microphone: RuntimePermission,
    headerActions: ChatHeaderActions,
) {
    val notice = remember { ChatNotice() }
    val voiceControls = rememberVoiceControls(current, viewModel, microphone, notice)
    val composerActions = baseActions.copy(onToggleVoice = voiceControls.toggle)
    val voicePermission = voiceControls.permissionPrompt
    val dededeOn by viewModel.dedede.active.collectAsStateWithLifecycle()
    val dedede = remember(dededeOn) { if (dededeOn) DededeShow() else null }
    val snapshot = rememberGraphicsLayer()
    dedede?.let { DededeRunner(it, LocalHapticFeedback.current) }
    Box {
        Surface(modifier = Modifier.fillMaxSize().then(if (dedede != null) Modifier.recordInto(snapshot) else Modifier)) {
            SidesChatContent(
                current,
                SidesComposer(composerActions, voicePermission, notice),
                headerActions,
                MessageActions(
                    onQuote = { viewModel.quote(it) },
                    onDelete = viewModel::deleteMessage,
                    onEdit = viewModel::startEdit,
                    onNotYours = { notice.show(R.string.chat_edit_not_yours) },
                    onCorrectWord = viewModel.words::correct,
                    onKeepWord = viewModel.words::keep,
                ),
                viewModel::selectTurn,
                dedede,
            )
        }
        dedede?.let { DededeOverlay(it, snapshot, onClear = viewModel.dedede::end) }
    }
}

internal class SidesComposer(
    val actions: ComposerActions,
    val voicePermission: VoicePermissionPrompt?,
    val notice: ChatNotice,
)

@Composable
internal fun SidesChatContent(
    current: ChatUiState.Ready,
    composer: SidesComposer,
    headerActions: ChatHeaderActions,
    messageActions: MessageActions,
    onSelectTurn: (ParticipantId) -> Unit,
    dedede: DededeShow? = null,
) {
    val conversation = current.conversation
    val hearingPersonsTurn = conversation.turn == ParticipantId.B
    val turnControl = @Composable {
        TurnControl(
            conversation = conversation,
            sidesSwapped = current.sidesSwapped,
            onSelect = onSelectTurn,
            modifier = Modifier.padding(Deaftly.spacing.space12),
        )
    }
    Column(modifier = Modifier.safeDrawingPadding()) {
        ChatHeader(current.textSize, headerActions)
        Column(modifier = Modifier.weight(1f)) {
            MessageList(
                conversation,
                current.textSize,
                current.sidesSwapped,
                messageActions,
                Modifier.weight(1f).fillMaxSize().onSizeChanged { dedede?.measure(it.height) },
                editable = { it.author == conversation.turn },
                editingId = current.draft.editing?.messageId,
            )
            if (dedede != null) {
                val them = conversation.participant(ParticipantId.B)
                DededeEntry(
                    them,
                    EntryLayout(current.textSize, ParticipantId.B.isOnRight(current.sidesSwapped), conversation.entryGap()),
                    dedede.text,
                )
                // The easter egg is meant to push the controls off the screen.
                turnControl()
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Composer(
                        participant = conversation.activeParticipant,
                        hasSent = conversation.messages.any { it.author == conversation.turn },
                        draft = current.draft,
                        actions = composer.actions,
                        layout = EntryLayout(current.textSize, conversation.turn.isOnRight(current.sidesSwapped), conversation.entryGap()),
                        voice = current.voice.takeIf { hearingPersonsTurn },
                        voicePermission = composer.voicePermission.takeIf { hearingPersonsTurn },
                    )
                    TransientNotice(composer.notice, Modifier.padding(horizontal = Deaftly.spacing.space24))
                }
            }
        }
        if (dedede == null) turnControl()
    }
}

@Composable
private fun rememberComposerActions(
    viewModel: ChatViewModel,
    onInsertTemplate: () -> Unit,
): ComposerActions =
    remember(viewModel, onInsertTemplate) {
        ComposerActions(
            onInsertTemplate = onInsertTemplate,
            onChange = viewModel.drafts::setComposition,
            onRemoveQuote = { viewModel.drafts.setQuote(null) },
            onSend = viewModel::send,
            onToggleVoice = {},
            onCancelEdit = viewModel.drafts::cancelEdit,
        )
    }

private class VoiceControls(
    val toggle: () -> Unit,
    val permissionPrompt: VoicePermissionPrompt?,
)

@Composable
private fun rememberVoiceControls(
    current: ChatUiState.Ready,
    viewModel: ChatViewModel,
    microphone: RuntimePermission,
    notice: ChatNotice,
): VoiceControls {
    val asking = rememberSaveable { mutableStateOf(false) }
    VoiceEffects(current, viewModel, microphone.access == PermissionAccess.Granted, asking)
    val toggle = {
        val voice = viewModel.voice
        when {
            current.voice.unavailable -> {
                notice.show(R.string.chat_voice_unavailable)
            }

            microphone.access == PermissionAccess.Granted -> {
                voice.toggle()
            }

            microphone.access == PermissionAccess.DeniedForGood -> {
                asking.value = !asking.value
            }

            else -> {
                asking.value = true
                microphone.request()
            }
        }
    }
    val prompt =
        if (asking.value && microphone.access != PermissionAccess.Granted) {
            VoicePermissionPrompt(microphone.access == PermissionAccess.DeniedForGood, microphone.request, microphone.openSettings)
        } else {
            null
        }
    return VoiceControls(toggle, prompt)
}

@Composable
private fun VoiceEffects(
    current: ChatUiState.Ready,
    viewModel: ChatViewModel,
    granted: Boolean,
    asking: MutableState<Boolean>,
) {
    val voiceOn = current.voice.on
    val editing = current.draft.editing != null
    val hearingPersonsTurn = current.conversation.turn == ParticipantId.B
    LifecycleStartEffect(granted) {
        viewModel.setListeningAllowed(foreground = true, permitted = granted)
        onStopOrDispose { viewModel.setListeningAllowed(foreground = false, permitted = granted) }
    }
    LaunchedEffect(granted) {
        if (!granted && voiceOn) viewModel.voice.turnOff()
    }
    LaunchedEffect(granted, asking.value, editing) {
        if (granted && asking.value && !editing) {
            asking.value = false
            viewModel.voice.turnOn()
        }
    }
    LaunchedEffect(hearingPersonsTurn, editing) {
        if (!hearingPersonsTurn || editing) asking.value = false
    }
}
