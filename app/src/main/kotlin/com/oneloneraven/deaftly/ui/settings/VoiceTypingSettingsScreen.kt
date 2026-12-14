package com.oneloneraven.deaftly.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.VoiceTypingSettings
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.components.spoken
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlin.math.roundToInt

private val ExplanationBorder = 1.5.dp

@Composable
fun VoiceTypingSettingsScreen(
    viewModel: VoiceTypingSettingsViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            DeaftlyTopBar(title = stringResource(R.string.voice_typing_title), onNavigate = onBack)
            settings?.let { VoiceTypingSettingsContent(it, viewModel::setLevel, viewModel::setKeepScreenOn, viewModel::setHideFillerWords) }
        }
    }
}

@Composable
fun VoiceTypingSettingsContent(
    settings: VoiceTypingSettings,
    onLevel: (MarkingLevel) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onHideFillerWords: (Boolean) -> Unit,
) {
    Column(
        modifier =
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space32),
    ) {
        Section(stringResource(R.string.marking_heading)) {
            val intro = stringResource(R.string.marking_intro)
            Text(intro, style = MaterialTheme.typography.bodyLarge, color = Deaftly.colors.ink, modifier = Modifier.spoken(intro))
            LevelSlider(settings.markingLevel, onLevel)
            LevelExplanation(settings.markingLevel)
        }
        Section(stringResource(R.string.while_listening_heading)) {
            CheckSetting(
                settings.keepScreenOn,
                stringResource(R.string.keep_screen_on_label),
                stringResource(R.string.keep_screen_on_explanation),
                onKeepScreenOn,
            )
            CheckSetting(
                settings.hideFillerWords,
                stringResource(R.string.hide_filler_words_label),
                stringResource(R.string.hide_filler_words_explanation),
                onHideFillerWords,
            )
        }
    }
}

@Composable
private fun CheckSetting(
    checked: Boolean,
    label: String,
    explanation: String,
    onChange: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4)) {
        CheckRow(checked, label, onChange)
        Text(
            explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = Deaftly.colors.inkSecondary,
            modifier = Modifier.spoken(explanation),
        )
    }
}

@Composable
private fun LevelSlider(
    level: MarkingLevel,
    onChange: (MarkingLevel) -> Unit,
) {
    val c = Deaftly.colors
    val levels = MarkingLevel.entries
    val label = stringResource(R.string.marking_slider_label)
    val state = stringResource(R.string.marking_level, level.ordinal, stringResource(level.nameRes()))
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4)) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = c.ink,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Slider(
            value = level.ordinal.toFloat(),
            onValueChange = { onChange(levels[it.roundToInt().coerceIn(levels.indices)]) },
            valueRange = 0f..levels.lastIndex.toFloat(),
            steps = levels.size - 2,
            colors =
                SliderDefaults.colors(
                    thumbColor = c.accentStrong,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.line,
                    activeTickColor = c.onAccent,
                    inactiveTickColor = c.outline,
                ),
            modifier =
                Modifier.fillMaxWidth().semantics {
                    contentDescription = label
                    stateDescription = state
                },
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Deaftly.spacing.space4).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            levels.forEach {
                Text(
                    text = it.ordinal.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (it == level) c.accentStrong else c.inkSecondary,
                )
            }
        }
    }
}

@Composable
private fun LevelExplanation(level: MarkingLevel) {
    val c = Deaftly.colors
    val shape = Deaftly.shapes.card
    val explanation = stringResource(level.explanationRes())
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(c.accentSoft, shape)
                .border(ExplanationBorder, c.accent, shape)
                .padding(Deaftly.spacing.space16)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8),
    ) {
        Text(
            text = stringResource(R.string.marking_level_heading, level.ordinal, stringResource(level.nameRes())),
            style = MaterialTheme.typography.titleMedium,
            color = c.ink,
        )
        Text(explanation, style = MaterialTheme.typography.bodyMedium, color = c.ink, modifier = Modifier.spoken(explanation))
    }
}

private fun MarkingLevel.nameRes(): Int =
    when (this) {
        MarkingLevel.Off -> R.string.marking_name_0
        MarkingLevel.UnknownWords -> R.string.marking_name_1
        MarkingLevel.Tight -> R.string.marking_name_2
        MarkingLevel.Medium -> R.string.marking_name_3
    }

private fun MarkingLevel.explanationRes(): Int =
    when (this) {
        MarkingLevel.Off -> R.string.marking_level_0
        MarkingLevel.UnknownWords -> R.string.marking_level_1
        MarkingLevel.Tight -> R.string.marking_level_2
        MarkingLevel.Medium -> R.string.marking_level_3
    }
