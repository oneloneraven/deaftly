package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.chat.ScriptLayout
import com.oneloneraven.deaftly.ui.chat.ScriptText
import com.oneloneraven.deaftly.ui.chat.TurnControl
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.LocalDarkTheme
import com.oneloneraven.deaftly.ui.theme.colours
import com.oneloneraven.deaftly.ui.theme.defaultShowScheme
import kotlin.math.abs
import kotlin.math.sin

private val ScreenMaxWidth = 360.dp
private val KeyHeight = 26.dp
private val KeyWidth = 21.dp
private val KeyGap = 4.dp
private val WaveHeight = 56.dp
private val WaveBarWidth = 5.dp
private const val UPSIDE_DOWN = 180f
private const val KEYS_TOP_ROW = 10
private const val KEYS_MIDDLE_ROW = 9
private const val KEYS_BOTTOM_ROW = 7
private const val SPACE_BAR_FRACTION = 0.5f
private const val WAVE_BARS = 18
private const val WAVE_FLOOR = 0.25f
private const val WAVE_FREQUENCY = 1.3f
private const val HIGHLIGHT_MARKER = "\u0000"

@Composable
internal fun TourIllustration(card: TourCard) {
    Column(
        modifier =
            Modifier
                .widthIn(max = ScreenMaxWidth)
                .fillMaxWidth()
                .background(Deaftly.colors.ground, Deaftly.shapes.card)
                .padding(vertical = Deaftly.spacing.space16)
                .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
    ) {
        if (card == TourCard.SideBySide) {
            SideBySidePicture()
        } else {
            Column(
                modifier = Modifier.padding(horizontal = Deaftly.spacing.space16),
                verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
            ) {
                when (card) {
                    TourCard.StartTyping -> StartTypingPicture()
                    TourCard.Templates -> TemplatesPicture()
                    TourCard.FaceToFace -> FaceToFacePicture()
                    TourCard.Transcribe -> TranscribePicture()
                    TourCard.SideBySide -> Unit
                }
            }
        }
    }
}

@Composable
private fun StartTypingPicture() {
    val show = defaultShowScheme(LocalDarkTheme.current).colours
    Text(
        text = stringResource(R.string.tour_start_typing_example),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = show.text,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(show.background, Deaftly.shapes.control)
                .padding(Deaftly.spacing.space16),
    )
    Keyboard()
}

@Composable
private fun TemplatesPicture() {
    val marked: (String) -> String = { "$HIGHLIGHT_MARKER$it$HIGHLIGHT_MARKER" }
    TemplateCard(
        stringResource(R.string.tour_templates_reception),
        highlighted(
            stringResource(
                R.string.tour_templates_reception_body,
                marked(stringResource(R.string.tour_templates_name)),
                marked(stringResource(R.string.tour_templates_time)),
            ),
        ),
    )
    TemplateCard(
        stringResource(R.string.tour_templates_coffee),
        highlighted(
            stringResource(R.string.tour_templates_coffee_body, marked(stringResource(R.string.tour_templates_coffee_order))),
        ),
    )
}

@Composable
private fun TemplateCard(
    title: String,
    body: AnnotatedString,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Deaftly.colors.surface, Deaftly.shapes.cardSmall)
                .padding(Deaftly.spacing.space12),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = Deaftly.colors.ink)
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = Deaftly.colors.inkSecondary)
    }
}

@Composable
private fun highlighted(text: String): AnnotatedString {
    val highlight = SpanStyle(background = Deaftly.colors.highlight, color = Deaftly.colors.onHighlight)
    return buildAnnotatedString {
        text.split(HIGHLIGHT_MARKER).forEachIndexed { index, piece ->
            if (index % 2 == 1) withStyle(highlight) { append(piece) } else append(piece)
        }
    }
}

@Composable
private fun FaceToFacePicture() {
    val words = stringResource(R.string.tour_face_to_face_example)
    val them = ColourRole.Orange.colours()
    Text(
        text = words,
        style = MaterialTheme.typography.titleLarge,
        color = them.onFill,
        textAlign = TextAlign.Center,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(them.fill, Deaftly.shapes.control)
                .padding(Deaftly.spacing.space16)
                .rotate(UPSIDE_DOWN),
    )
    Text(
        text = words,
        style = MaterialTheme.typography.bodyLarge,
        color = Deaftly.colors.ink,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Deaftly.colors.surface, Deaftly.shapes.control)
                .padding(Deaftly.spacing.space12),
    )
    Keyboard()
}

@Composable
private fun SideBySidePicture() {
    val amara = Participant(ParticipantId.A, ColourRole.Indigo, stringResource(R.string.tour_name_amara))
    val jamal = Participant(ParticipantId.B, ColourRole.Orange, stringResource(R.string.tour_name_jamal))
    ScriptLine(amara, stringResource(R.string.tour_side_by_side_ask), onRight = true)
    ScriptLine(jamal, stringResource(R.string.tour_side_by_side_answer), onRight = false)
    ScriptLine(amara, stringResource(R.string.tour_side_by_side_thanks), onRight = true)
    TurnControl(
        conversation = Conversation(amara, jamal, turn = ParticipantId.B),
        sidesSwapped = false,
        onSelect = {},
        modifier = Modifier.padding(horizontal = Deaftly.spacing.space16),
    )
}

@Composable
private fun ScriptLine(
    author: Participant,
    text: String,
    onRight: Boolean,
) {
    ScriptLayout(tag = author, onRight = onRight) {
        ScriptText(AnnotatedString(text), ChatTextSize.Small, if (onRight) TextAlign.End else TextAlign.Start)
    }
}

@Composable
private fun ColumnScope.TranscribePicture() {
    val wave = Deaftly.colors.accent
    Canvas(modifier = Modifier.fillMaxWidth().height(WaveHeight)) {
        val bar = WaveBarWidth.toPx()
        val step = size.width / WAVE_BARS
        repeat(WAVE_BARS) { index ->
            val level = WAVE_FLOOR + (1f - WAVE_FLOOR) * abs(sin(index * WAVE_FREQUENCY))
            val height = size.height * level
            drawRoundRect(
                color = wave,
                topLeft = Offset(index * step + (step - bar) / 2, (size.height - height) / 2),
                size = Size(bar, height),
                cornerRadius = CornerRadius(bar / 2),
            )
        }
    }
    Icon(
        imageVector = DeaftlyIcons.ChevronDown,
        contentDescription = null,
        tint = Deaftly.colors.inkSecondary,
        modifier = Modifier.align(Alignment.CenterHorizontally),
    )
    Text(
        text = stringResource(R.string.tour_transcribe_example),
        style = MaterialTheme.typography.titleMedium,
        color = Deaftly.colors.ink,
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Deaftly.colors.surface, Deaftly.shapes.control)
                .padding(Deaftly.spacing.space12),
    )
}

@Composable
private fun Keyboard() {
    val key = Modifier.background(Deaftly.colors.surface, Deaftly.shapes.chip)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(Deaftly.colors.surfaceSunken, Deaftly.shapes.control)
                .padding(Deaftly.spacing.space8),
        verticalArrangement = Arrangement.spacedBy(KeyGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        listOf(KEYS_TOP_ROW, KEYS_MIDDLE_ROW, KEYS_BOTTOM_ROW).forEach { keys ->
            Row(horizontalArrangement = Arrangement.spacedBy(KeyGap)) {
                repeat(keys) { Box(Modifier.size(width = KeyWidth, height = KeyHeight).then(key)) }
            }
        }
        Box(Modifier.fillMaxWidth(SPACE_BAR_FRACTION).height(KeyHeight).then(key))
    }
}
