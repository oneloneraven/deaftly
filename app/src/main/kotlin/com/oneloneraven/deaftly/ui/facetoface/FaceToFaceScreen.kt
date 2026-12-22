package com.oneloneraven.deaftly.ui.facetoface

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.ui.chat.Composer
import com.oneloneraven.deaftly.ui.chat.ComposerActions
import com.oneloneraven.deaftly.ui.chat.Draft
import com.oneloneraven.deaftly.ui.chat.EntryLayout
import com.oneloneraven.deaftly.ui.chat.rememberChatFormatting
import com.oneloneraven.deaftly.ui.components.ContinueSideBySide
import com.oneloneraven.deaftly.ui.components.DeaftlyIconButton
import com.oneloneraven.deaftly.ui.editor.ConfirmDialog
import com.oneloneraven.deaftly.ui.editor.ConfirmSpec
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.colours

private const val HALF_ROTATION = 180f
private const val OWN_INDEX = 0f
private const val STRANGER_INDEX = 1f
private const val BAR_INDEX = 2f
private const val SCROLL_TO_END = 1_000_000f
private val CaretWidth = 3.dp

data class FaceToFaceActions(
    val onDraft: (Composition) -> Unit,
    val onInsertTemplate: () -> Unit,
    val onSend: () -> Unit,
    val onEnd: () -> Unit,
    val onContinue: () -> Unit,
)

@Composable
fun FaceToFaceScreen(
    viewModel: FaceToFaceViewModel,
    onEnd: () -> Unit,
    onContinue: (Route.Chat) -> Unit,
    onInsertTemplate: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    state.own?.let { own ->
        FaceToFaceContent(
            messages = state.messages,
            draft = state.draft,
            own = own,
            actions =
                FaceToFaceActions(
                    onDraft = viewModel::updateDraft,
                    onInsertTemplate = onInsertTemplate,
                    onSend = viewModel::send,
                    onEnd = onEnd,
                    onContinue = { onContinue(viewModel.continueAsChat()) },
                ),
        )
    }
}

@Composable
fun FaceToFaceContent(
    messages: List<FormattedText>,
    draft: Composition,
    own: Participant,
    actions: FaceToFaceActions,
) {
    var confirmingEnd by rememberSaveable { mutableStateOf(false) }
    val requestEnd = { if (messages.isEmpty()) actions.onEnd() else confirmingEnd = true }
    BackHandler(onBack = requestEnd)
    val sideInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    val bottomInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            StrangerHalf(
                messages = messages,
                live = draft.content,
                caret = own.colour.colours().fill,
                modifier = Modifier.weight(1f).semantics { traversalIndex = STRANGER_INDEX },
            )
            TopBar(requestEnd, actions.onContinue, Modifier.semantics { traversalIndex = BAR_INDEX }.windowInsetsPadding(sideInsets))
            OwnHalf(draft, own, actions, Modifier.semantics { traversalIndex = OWN_INDEX }.windowInsetsPadding(bottomInsets))
        }
    }
    if (confirmingEnd) {
        ConfirmDialog(
            spec =
                ConfirmSpec(
                    title = stringResource(R.string.chat_end_title),
                    text = stringResource(R.string.chat_end_text),
                    confirm = stringResource(R.string.chat_end_confirm),
                    dismiss = stringResource(R.string.chat_end_keep),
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

@Composable
private fun TopBar(
    onEnd: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .semantics { isTraversalGroup = true }
                .padding(horizontal = Deaftly.spacing.space12, vertical = Deaftly.spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DeaftlyIconButton(DeaftlyIcons.Close, stringResource(R.string.f2f_close), onEnd)
        ContinueSideBySide(onContinue)
    }
}

@Composable
private fun StrangerHalf(
    messages: List<FormattedText>,
    live: FormattedText,
    caret: Color,
    modifier: Modifier,
) {
    val list = rememberLazyListState()
    var following by remember { mutableStateOf(true) }
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.collect { scrolling -> if (!scrolling) following = !list.canScrollForward }
    }
    LaunchedEffect(messages.size) { following = true }
    LaunchedEffect(messages.size, live) {
        if (following) list.scrollBy(SCROLL_TO_END)
    }
    val description = stringResource(R.string.f2f_stranger_list)
    val liveLabel = stringResource(R.string.f2f_live, live.text)
    val formatting = rememberChatFormatting()
    val c = Deaftly.colors
    LazyColumn(
        state = list,
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer { rotationZ = HALF_ROTATION }
                .background(c.surfaceSunken)
                .semantics {
                    isTraversalGroup = true
                    contentDescription = description
                },
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
        contentPadding = rotatedContentPadding(),
    ) {
        if (messages.isEmpty() && live.isBlank) {
            item(key = "welcome") {
                Text(stringResource(R.string.f2f_welcome), style = MaterialTheme.typography.displaySmall, color = c.inkMuted)
            }
        }
        itemsIndexed(messages, key = { index, _ -> index }) { _, message ->
            Text(formatting.annotate(message.spans), style = MaterialTheme.typography.displaySmall, color = c.inkSecondary)
        }
        if (!live.isBlank) {
            item(key = "live") {
                val caretWidth = CaretWidth
                Text(
                    text = formatting.annotate(live.spans),
                    style = MaterialTheme.typography.displaySmall,
                    color = c.ink,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .drawBehind { drawLine(caret, Offset(0f, 0f), Offset(0f, size.height), caretWidth.toPx()) }
                            .padding(start = Deaftly.spacing.space12)
                            .semantics { contentDescription = liveLabel },
                )
            }
        }
    }
}

@Composable
private fun rotatedContentPadding(): PaddingValues {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    val direction = LocalLayoutDirection.current
    val margin = Deaftly.spacing.space16
    return PaddingValues(
        start = margin + insets.calculateRightPadding(direction),
        top = margin,
        end = margin + insets.calculateLeftPadding(direction),
        bottom = margin + insets.calculateTopPadding(),
    )
}

@Composable
private fun OwnHalf(
    draft: Composition,
    own: Participant,
    actions: FaceToFaceActions,
    modifier: Modifier,
) {
    Composer(
        participant = own,
        hasSent = true,
        draft = Draft(draft),
        actions =
            ComposerActions(
                onInsertTemplate = actions.onInsertTemplate,
                onChange = { _, composition -> actions.onDraft(composition) },
                onSend = actions.onSend,
            ),
        layout = EntryLayout(ChatTextSize.Default, onRight = true, gap = 0.dp, named = false),
        modifier = modifier.semantics { isTraversalGroup = true },
    )
}
