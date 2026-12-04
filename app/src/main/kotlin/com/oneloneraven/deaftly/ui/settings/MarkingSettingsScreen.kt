package com.oneloneraven.deaftly.ui.settings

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
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.ui.components.DeaftlyTopBar
import com.oneloneraven.deaftly.ui.components.spoken
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlin.math.roundToInt

@Composable
fun MarkingSettingsScreen(
    viewModel: MarkingSettingsViewModel,
    onBack: () -> Unit,
) {
    val level by viewModel.level.collectAsStateWithLifecycle()
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            DeaftlyTopBar(title = stringResource(R.string.marking_title), onNavigate = onBack)
            level?.let { MarkingSettingsContent(it, viewModel::setLevel) }
        }
    }
}

@Composable
fun MarkingSettingsContent(
    level: MarkingLevel,
    onChange: (MarkingLevel) -> Unit,
) {
    val c = Deaftly.colors
    val levels = MarkingLevel.entries
    val levelLabel = stringResource(R.string.marking_level, level.ordinal)
    Column(
        modifier =
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space8),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
    ) {
        val intro = stringResource(R.string.marking_intro)
        Text(text = intro, style = MaterialTheme.typography.bodyLarge, color = c.ink, modifier = Modifier.spoken(intro))
        Column {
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
                modifier = Modifier.fillMaxWidth().semantics { stateDescription = levelLabel },
            )
            Row(
                modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                levels.forEach {
                    Text(
                        text = it.ordinal.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (it == level) c.ink else c.inkSecondary,
                    )
                }
            }
        }
        val explanation = stringResource(level.explanationRes())
        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyMedium,
            color = c.ink,
            modifier = Modifier.spoken(explanation).semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

private fun MarkingLevel.explanationRes(): Int =
    when (this) {
        MarkingLevel.Off -> R.string.marking_level_0
        MarkingLevel.UnknownWords -> R.string.marking_level_1
        MarkingLevel.Tight -> R.string.marking_level_2
        MarkingLevel.Medium -> R.string.marking_level_3
    }
