package com.oneloneraven.deaftly.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.ui.show.labelRes
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.DeaftlyColors
import com.oneloneraven.deaftly.ui.theme.colours
import com.oneloneraven.deaftly.ui.theme.deaftlyColors

private val ThumbnailHeight = 74.dp
private val StackedThumbnailWidth = 96.dp
private val StackedThumbnailHeight = 56.dp
private val ThumbnailBorder = 1.5.dp
private val SelectedThumbnailBorder = 2.5.dp

@Composable
internal fun ThemePicker(
    selected: ThemeMode,
    highContrast: Boolean,
    onSelect: (ThemeMode) -> Unit,
) {
    val labels = ThemeMode.entries.associateWith { stringResource(it.labelRes()) }
    val systemHint = stringResource(R.string.settings_appearance_system_hint)
    val gap = Deaftly.spacing.space8
    val style = MaterialTheme.typography.titleSmall
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columnWidth = (maxWidth - gap * (ThemeMode.entries.size - 1)) / ThemeMode.entries.size
        val widest = labels.values.maxOf { measurer.measure(it, style).size.width }
        val fitsInRow = with(LocalDensity.current) { widest.toDp() } <= columnWidth
        val optionDescription = { mode: ThemeMode -> if (mode == ThemeMode.System) systemHint else null }
        if (fitsInRow) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                ThemeMode.entries.forEach { mode ->
                    PictureOption(
                        selected = mode == selected,
                        label = labels.getValue(mode),
                        description = optionDescription(mode),
                        onClick = { onSelect(mode) },
                        modifier = Modifier.weight(1f),
                    ) { ThemeThumbnail(mode, highContrast) }
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                ThemeMode.entries.forEach { mode ->
                    StackedPictureOption(
                        selected = mode == selected,
                        label = labels.getValue(mode),
                        description = optionDescription(mode),
                        onClick = { onSelect(mode) },
                    ) { ThemeThumbnail(mode, highContrast) }
                }
            }
        }
    }
}

@Composable
internal fun ShowSchemePicker(
    selected: ShowScheme,
    onSelect: (ShowScheme) -> Unit,
) {
    val label = { scheme: ShowScheme -> scheme.labelRes() }
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space4)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
            ShowScheme.entries.forEach { scheme ->
                PictureOption(
                    selected = scheme == selected,
                    label = null,
                    description = stringResource(label(scheme)).capitalised(),
                    onClick = { onSelect(scheme) },
                    modifier = Modifier.weight(1f),
                ) { SchemeThumbnail(scheme) }
            }
        }
        Text(
            text = stringResource(label(selected)).capitalised(),
            style = MaterialTheme.typography.titleSmall,
            color = Deaftly.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
        )
    }
}

@Composable
private fun PictureOption(
    selected: Boolean,
    label: String?,
    description: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit,
) {
    Column(
        modifier =
            modifier
                .clip(Deaftly.shapes.controlSmall)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .optionSemantics(description),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Thumbnail(selected, Modifier.fillMaxWidth().height(ThumbnailHeight), picture)
        OptionRadio(selected)
        if (label != null) {
            Text(text = label, style = MaterialTheme.typography.titleSmall, color = Deaftly.colors.ink, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun StackedPictureOption(
    selected: Boolean,
    label: String,
    description: String?,
    onClick: () -> Unit,
    picture: @Composable () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(Deaftly.shapes.controlSmall)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .optionSemantics(description),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8),
    ) {
        Thumbnail(selected, Modifier.width(StackedThumbnailWidth).height(StackedThumbnailHeight), picture)
        OptionRadio(selected)
        Text(text = label, style = MaterialTheme.typography.titleSmall, color = Deaftly.colors.ink, modifier = Modifier.weight(1f))
    }
}

private fun Modifier.optionSemantics(description: String?): Modifier =
    if (description == null) this else semantics { contentDescription = description }

@Composable
private fun OptionRadio(selected: Boolean) {
    val c = Deaftly.colors
    RadioButton(
        selected = selected,
        onClick = null,
        colors = RadioButtonDefaults.colors(selectedColor = c.accentStrong, unselectedColor = c.outline),
    )
}

@Composable
private fun Thumbnail(
    selected: Boolean,
    modifier: Modifier,
    picture: @Composable () -> Unit,
) {
    val c = Deaftly.colors
    val shape = Deaftly.shapes.controlSmall
    Box(
        modifier =
            modifier
                .clip(shape)
                .border(if (selected) SelectedThumbnailBorder else ThumbnailBorder, if (selected) c.accent else c.line, shape)
                .clearAndSetSemantics {},
    ) { picture() }
}

private fun String.capitalised() = replaceFirstChar { it.uppercase() }

private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.System -> R.string.settings_appearance_system
        ThemeMode.Light -> R.string.settings_appearance_light
        ThemeMode.Dark -> R.string.settings_appearance_dark
    }
