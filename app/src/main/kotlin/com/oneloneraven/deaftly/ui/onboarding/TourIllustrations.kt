package com.oneloneraven.deaftly.ui.onboarding

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.template.Placeholder
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.core.template.TemplateFill
import com.oneloneraven.deaftly.ui.chat.ChatHeaderActions
import com.oneloneraven.deaftly.ui.chat.ChatUiState
import com.oneloneraven.deaftly.ui.chat.SidesChatContent
import com.oneloneraven.deaftly.ui.chat.SidesComposer
import com.oneloneraven.deaftly.ui.conversation.ChatNotice
import com.oneloneraven.deaftly.ui.conversation.ChatSave
import com.oneloneraven.deaftly.ui.conversation.ComposerActions
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.MessageActions
import com.oneloneraven.deaftly.ui.conversation.VoiceTypingState
import com.oneloneraven.deaftly.ui.facetoface.FaceToFaceActions
import com.oneloneraven.deaftly.ui.facetoface.FaceToFaceContent
import com.oneloneraven.deaftly.ui.fill.FillActions
import com.oneloneraven.deaftly.ui.fill.FillContent
import com.oneloneraven.deaftly.ui.fill.fillState
import com.oneloneraven.deaftly.ui.show.ShowActions
import com.oneloneraven.deaftly.ui.show.ShowContent
import com.oneloneraven.deaftly.ui.theme.BrandInk
import com.oneloneraven.deaftly.ui.theme.LocalDarkTheme
import com.oneloneraven.deaftly.ui.theme.defaultShowScheme
import com.oneloneraven.deaftly.ui.transcribe.TranscribeActions
import com.oneloneraven.deaftly.ui.transcribe.TranscribeContent
import com.oneloneraven.deaftly.ui.transcribe.TranscribeUiState

private val ScreenWidth = 320.dp
private val ScreenHeight = 680.dp
private val Bezel = 10.dp
private val FrameCorner = 44.dp
private val ScreenCorner = 34.dp

@Composable
internal fun TourIllustration(card: TourCard) {
    PhonePreview {
        when (card) {
            TourCard.StartTyping -> StartTypingScreen()
            TourCard.Templates -> TemplatesScreen()
            TourCard.FaceToFace -> FaceToFaceScreen()
            TourCard.SideBySide -> SideBySideScreen()
            TourCard.Transcribe -> TranscribeScreen()
        }
    }
}

@Composable
private fun PhonePreview(content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        val landscape = constraints.hasBoundedHeight && maxWidth > maxHeight
        val screen = if (landscape) DpSize(ScreenHeight, ScreenWidth) else DpSize(ScreenWidth, ScreenHeight)
        val frameWidth = screen.width + Bezel * 2
        val frameHeight = screen.height + Bezel * 2
        val fit =
            if (constraints.hasBoundedHeight) {
                min(maxWidth / frameWidth.value, maxHeight / frameHeight.value)
            } else {
                maxWidth / frameWidth.value
            }
        val scale = fit.value
        Box(
            modifier =
                Modifier
                    .size(frameWidth * scale, frameHeight * scale)
                    .clip(RoundedCornerShape(FrameCorner * scale))
                    .background(BrandInk)
                    .padding(Bezel * scale)
                    .clip(RoundedCornerShape(ScreenCorner * scale)),
        ) {
            ScreenAtScale(screen, scale, content)
            Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }
}

@Composable
private fun ScreenAtScale(
    screen: DpSize,
    scale: Float,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val isolatedBack =
        remember(lifecycle) {
            object : OnBackPressedDispatcherOwner {
                override val lifecycle = lifecycle
                override val onBackPressedDispatcher = OnBackPressedDispatcher()
            }
        }
    CompositionLocalProvider(
        LocalDensity provides Density(density.density * scale, fontScale = 1f),
        LocalInspectionMode provides true,
        LocalOnBackPressedDispatcherOwner provides isolatedBack,
    ) {
        Box(Modifier.requiredSize(screen).consumeWindowInsets(WindowInsets.safeDrawing)) { content() }
    }
}

@Composable
private fun StartTypingScreen() {
    ShowContent(
        text = stringResource(R.string.tour_start_typing_example),
        scheme = defaultShowScheme(LocalDarkTheme.current),
        onCycleScheme = {},
        actions = ShowActions(onClose = {}, onEdit = {}, onContinueAsChat = {}),
    )
}

@Composable
private fun TemplatesScreen() {
    val template =
        Template(
            id = "tour",
            title = stringResource(R.string.tour_templates_reception),
            category = "",
            body = stringResource(R.string.tour_templates_reception_body, "{name}", "{time}"),
            placeholders =
                mapOf(
                    "name" to Placeholder("name", "", PlaceholderType.Typing),
                    "time" to Placeholder("time", "", PlaceholderType.Typing),
                ),
        )
    val fill =
        TemplateFill()
            .set("name", stringResource(R.string.tour_templates_name))
            .set("time", stringResource(R.string.tour_templates_time))
    FillContent(
        state = fillState(template, fill),
        actions =
            FillActions(
                onBack = {},
                onEdit = {},
                onShow = {},
                onActivate = {},
                onDismiss = {},
                onChoose = {},
                onRemove = { _, _ -> },
                onScan = {},
            ),
    )
}

@Composable
private fun FaceToFaceScreen() {
    FaceToFaceContent(
        messages = emptyList(),
        draft = Composition(FormattedText(stringResource(R.string.tour_face_to_face_example))),
        own = Participant(ParticipantId.A, ColourRole.Indigo, stringResource(R.string.tour_name_amara)),
        actions = FaceToFaceActions(onDraft = {}, onInsertTemplate = {}, onSend = {}, onEnd = {}, onContinue = {}),
    )
}

@Composable
private fun SideBySideScreen() {
    val amara = Participant(ParticipantId.A, ColourRole.Indigo, stringResource(R.string.tour_name_amara))
    val jamal = Participant(ParticipantId.B, ColourRole.Orange, stringResource(R.string.tour_name_jamal))
    val conversation =
        Conversation(amara, jamal)
            .append(RichText.spans(stringResource(R.string.tour_side_by_side_ask)))
            .withTurn(ParticipantId.B)
            .append(RichText.spans(stringResource(R.string.tour_side_by_side_answer)))
            .withTurn(ParticipantId.A)
            .append(RichText.spans(stringResource(R.string.tour_side_by_side_thanks)))
    Surface(modifier = Modifier.fillMaxSize()) { SidesChatScreen(conversation) }
}

@Composable
private fun SidesChatScreen(conversation: Conversation) {
    SidesChatContent(
        current = ChatUiState.Ready(conversation, ChatTextSize.Default, sidesSwapped = false, drafts = emptyMap()),
        composer =
            SidesComposer(
                ComposerActions(
                    onInsertTemplate = {},
                    onChange = { _, _ -> },
                    onRemoveQuote = {},
                    onSend = {},
                    onToggleVoice = {},
                ),
                voicePermission = null,
                notice = remember { ChatNotice() },
            ),
        headerActions = ChatHeaderActions(onEnd = {}, onEditParticipants = {}, onSetTextSize = {}, onSwitchSides = {}),
        messageActions = MessageActions(onQuote = {}, onDelete = {}, onEdit = {}),
        onSelectTurn = {},
    )
}

@Composable
private fun TranscribeScreen() {
    TranscribeContent(
        state =
            TranscribeUiState(
                heard = listOf(Heard(stringResource(R.string.tour_transcribe_example))),
                textSize = ChatTextSize.Large,
                voice = VoiceTypingState(on = true, listening = true, hearing = true),
            ),
        permissionPrompt = null,
        actions =
            TranscribeActions(
                onEnd = {},
                onFlip = {},
                onToggleListening = {},
                onContinue = {},
                isEmpty = { true },
            ),
        save = ChatSave(rememberCoroutineScope()) { false },
    )
}
