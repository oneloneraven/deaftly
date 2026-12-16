package com.oneloneraven.deaftly.ui.transcribe

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.ui.chat.Heard
import com.oneloneraven.deaftly.ui.chat.MarkChoice
import com.oneloneraven.deaftly.ui.chat.MarkedText
import com.oneloneraven.deaftly.ui.chat.Marking
import com.oneloneraven.deaftly.ui.chat.VoicePermissionCard
import com.oneloneraven.deaftly.ui.chat.VoicePermissionPrompt
import com.oneloneraven.deaftly.ui.chat.chatTextStyle
import com.oneloneraven.deaftly.ui.chat.markedDescription
import com.oneloneraven.deaftly.ui.chat.rememberMarkCommands
import com.oneloneraven.deaftly.ui.components.DeaftlyIconButton
import com.oneloneraven.deaftly.ui.components.KeepScreenOn
import com.oneloneraven.deaftly.ui.components.SecondaryButton
import com.oneloneraven.deaftly.ui.components.SheetHandle
import com.oneloneraven.deaftly.ui.editor.ConfirmDialog
import com.oneloneraven.deaftly.ui.editor.ConfirmSpec
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.permissions.PermissionAccess
import com.oneloneraven.deaftly.ui.permissions.RuntimePermission
import com.oneloneraven.deaftly.ui.permissions.rememberMicrophonePermission
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val HALF_ROTATION = 180f
private const val QUARTER_ROTATION = 90f
private const val SCROLL_TO_END = 100_000f
private val CaretWidth = 3.dp

@Composable
fun TranscribeScreen(
    viewModel: TranscribeViewModel,
    onEnd: () -> Unit,
    onContinue: (Route.Chat) -> Unit,
    onOpenVoiceTyping: () -> Unit = {},
    microphone: RuntimePermission = rememberMicrophonePermission(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val granted = microphone.access == PermissionAccess.Granted
    LifecycleStartEffect(granted) {
        viewModel.setListeningAllowed(granted)
        onStopOrDispose { viewModel.setListeningAllowed(false) }
    }
    LaunchedEffect(Unit) {
        if (microphone.access == PermissionAccess.NotAsked) microphone.request()
    }
    val prompt =
        if (granted) {
            null
        } else {
            VoicePermissionPrompt(microphone.access == PermissionAccess.DeniedForGood, microphone.request, microphone.openSettings)
        }
    TranscribeContent(
        state = state,
        permissionPrompt = prompt,
        actions =
            TranscribeActions(
                onEnd = onEnd,
                onFlip = viewModel::flipBanner,
                onToggleBanner = viewModel::toggleBanner,
                onToggleListening = viewModel::toggleListening,
                onContinue = { onContinue(viewModel.continueAsChat()) },
                isEmpty = { viewModel.isEmpty },
                onCorrectWord = viewModel::correctWord,
                onKeepWord = viewModel::keepWord,
                onOpenVoiceTyping = onOpenVoiceTyping,
            ),
    )
}

class TranscribeActions(
    val onEnd: () -> Unit,
    val onFlip: () -> Unit,
    val onToggleListening: () -> Unit,
    val onContinue: () -> Unit,
    val isEmpty: () -> Boolean,
    val onCorrectWord: (messageId: Int, start: Int, word: String) -> Unit = { _, _, _ -> },
    val onKeepWord: (messageId: Int, start: Int) -> Unit = { _, _ -> },
    val onOpenVoiceTyping: () -> Unit = {},
    val onToggleBanner: () -> Unit = {},
)

@Composable
fun TranscribeContent(
    state: TranscribeUiState,
    permissionPrompt: VoicePermissionPrompt?,
    actions: TranscribeActions,
) {
    var confirmingEnd by rememberSaveable { mutableStateOf(false) }
    val requestEnd = { if (actions.isEmpty()) actions.onEnd() else confirmingEnd = true }
    BackHandler(onBack = requestEnd)
    KeepScreenOn(state.keepScreenOn)
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
            Banner(state.bannerFacesThem, state.bannerHidden, actions.onToggleBanner)
            TopBar(state, permissionPrompt == null, requestEnd, actions)
            Transcript(state, permissionPrompt, actions, Modifier.weight(1f))
            BottomBar(actions.onContinue)
        }
    }
    if (confirmingEnd) {
        ConfirmDialog(
            spec =
                ConfirmSpec(
                    title = stringResource(R.string.listen_end_title),
                    text = stringResource(R.string.listen_end_text),
                    confirm = stringResource(R.string.listen_end_confirm),
                    dismiss = stringResource(R.string.listen_end_keep),
                    destructive = true,
                ),
            onConfirm = {
                confirmingEnd = false
                actions.onEnd()
            },
            onDismiss = { confirmingEnd = false },
        )
    }
}

private enum class BannerPosition { Open, Closed }

@Composable
private fun Banner(
    facesThem: Boolean,
    hidden: Boolean,
    onToggle: () -> Unit,
) {
    val c = Deaftly.colors
    val drawer = remember { AnchoredDraggableState(if (hidden) BannerPosition.Closed else BannerPosition.Open) }
    val scope = rememberCoroutineScope()
    val latestHidden by rememberUpdatedState(hidden)
    val latestToggle by rememberUpdatedState(onToggle)
    LaunchedEffect(hidden) {
        val target = if (hidden) BannerPosition.Closed else BannerPosition.Open
        if (drawer.settledValue != target) drawer.animateTo(target)
    }
    LaunchedEffect(drawer) {
        snapshotFlow { drawer.settledValue }.collect { if ((it == BannerPosition.Closed) != latestHidden) latestToggle() }
    }
    val closed = drawer.currentValue == BannerPosition.Closed
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(c.accentSoft)
                .anchoredDraggable(drawer, Orientation.Vertical),
    ) {
        Text(
            text = stringResource(if (facesThem) R.string.listen_banner_above else R.string.listen_banner_below),
            style = MaterialTheme.typography.headlineMedium,
            color = c.ink,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clipToBounds()
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        val full = placeable.height.toFloat()
                        drawer.updateAnchors(
                            DraggableAnchors {
                                BannerPosition.Open at 0f
                                BannerPosition.Closed at -full
                            },
                        )
                        val offset = if (drawer.offset.isNaN()) 0f else drawer.offset
                        val shown = (full + offset).roundToInt().coerceIn(0, placeable.height)
                        layout(placeable.width, shown) { placeable.place(0, shown - placeable.height) }
                    }.padding(start = Deaftly.spacing.space16, end = Deaftly.spacing.space16, top = Deaftly.spacing.space24)
                    .graphicsLayer { rotationZ = if (facesThem) HALF_ROTATION else 0f }
                    .then(if (closed) Modifier.clearAndSetSemantics {} else Modifier.semantics { heading() }),
        )
        BannerHandle(closed) {
            scope.launch { drawer.animateTo(if (closed) BannerPosition.Open else BannerPosition.Closed) }
        }
    }
}

@Composable
private fun BannerHandle(
    closed: Boolean,
    onTap: () -> Unit,
) {
    val label = stringResource(if (closed) R.string.listen_banner_show else R.string.listen_banner_hide)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onTap)
                .clearAndSetSemantics {
                    contentDescription = label
                    role = Role.Button
                    onClick {
                        onTap()
                        true
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        SheetHandle(Deaftly.colors.accent)
    }
}

@Composable
private fun TopBar(
    state: TranscribeUiState,
    canListen: Boolean,
    onEnd: () -> Unit,
    actions: TranscribeActions,
) {
    val facesThem = state.bannerFacesThem
    val listening = state.voice.on
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { isTraversalGroup = true }
                .padding(horizontal = Deaftly.spacing.space12, vertical = Deaftly.spacing.space8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DeaftlyIconButton(DeaftlyIcons.Close, stringResource(R.string.listen_close), onEnd)
        Row {
            DeaftlyIconButton(
                if (listening) DeaftlyIcons.Stop else DeaftlyIcons.Mic,
                stringResource(if (listening) R.string.listen_pause else R.string.listen_resume),
                actions.onToggleListening,
                enabled = canListen && !state.voice.unavailable,
            )
            DeaftlyIconButton(
                DeaftlyIcons.SwitchSides,
                stringResource(if (facesThem) R.string.listen_flip_to_you else R.string.listen_flip_to_them),
                actions.onFlip,
                Modifier.rotate(QUARTER_ROTATION),
            )
            DeaftlyIconButton(DeaftlyIcons.Settings, stringResource(R.string.voice_typing_settings), actions.onOpenVoiceTyping)
        }
    }
}

@Composable
private fun Transcript(
    state: TranscribeUiState,
    permissionPrompt: VoicePermissionPrompt?,
    actions: TranscribeActions,
    modifier: Modifier,
) {
    val list = rememberLazyListState()
    val live = state.voice.live
    LaunchedEffect(state.heard.size, live) { list.scrollBy(SCROLL_TO_END) }
    val c = Deaftly.colors
    val style = chatTextStyle(state.textSize.sp)
    val description = stringResource(R.string.listen_transcript)
    val liveLabel = stringResource(R.string.listen_live, live)
    LazyColumn(
        state = list,
        modifier =
            modifier.fillMaxWidth().semantics {
                isTraversalGroup = true
                contentDescription = description
            },
        contentPadding = PaddingValues(Deaftly.spacing.space16),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
    ) {
        if (permissionPrompt != null) {
            item(key = "permission") { VoicePermissionCard(permissionPrompt) }
        }
        itemsIndexed(state.heard, key = { index, _ -> index }) { index, line ->
            HeardText(index, line, style, actions)
        }
        if (live.isNotBlank()) {
            item(key = "live") {
                val caret = c.accent
                Text(
                    text = live,
                    style = style,
                    color = c.inkSecondary,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .drawBehind { drawLine(caret, Offset(0f, 0f), Offset(0f, size.height), CaretWidth.toPx()) }
                            .padding(start = Deaftly.spacing.space12)
                            .semantics { contentDescription = liveLabel },
                )
            }
        }
        if (permissionPrompt == null && state.needsStatus) {
            item(key = "status") { Status(state) }
        }
    }
}

@Composable
private fun HeardText(
    messageId: Int,
    line: Heard,
    style: TextStyle,
    actions: TranscribeActions,
) {
    if (line.marks.isEmpty()) {
        Text(line.text, style = style, color = Deaftly.colors.ink)
        return
    }
    var openMark by remember { mutableStateOf<Int?>(null) }
    val commands = rememberMarkCommands(line.text, line.marks) { openMark = it }
    val description = markedDescription(line.text, line.text, line.marks)
    Box(
        Modifier.semantics(mergeDescendants = true) {
            contentDescription = description
            customActions =
                commands.map { command ->
                    CustomAccessibilityAction(command.label) {
                        command.run()
                        true
                    }
                }
        },
    ) {
        MarkedText(
            AnnotatedString(line.text),
            style,
            Deaftly.colors.ink,
            TextAlign.Start,
            Marking(
                marks = line.marks,
                open = openMark,
                onOpen = { openMark = it },
                choice =
                    MarkChoice(
                        replace = { start, word -> actions.onCorrectWord(messageId, start, word) },
                        keep = { start -> actions.onKeepWord(messageId, start) },
                    ),
            ),
        )
    }
}

private val TranscribeUiState.needsStatus: Boolean
    get() = (heard.isEmpty() && voice.live.isBlank()) || !voice.on || voice.unavailable

@Composable
private fun Status(state: TranscribeUiState) {
    val text =
        when {
            state.voice.unavailable -> R.string.listen_unavailable
            state.voice.listening && !state.voice.hearing -> R.string.listen_starting
            state.voice.on -> R.string.listen_waiting
            else -> R.string.listen_paused
        }
    Text(
        text = stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = Deaftly.colors.inkMuted,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun BottomBar(onContinue: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space12),
        contentAlignment = Alignment.Center,
    ) {
        SecondaryButton(stringResource(R.string.f2f_continue), onContinue, icon = DeaftlyIcons.SideBySide)
    }
}
