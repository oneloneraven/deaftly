package com.oneloneraven.deaftly.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.DeaftlyColors
import com.oneloneraven.deaftly.ui.theme.colours
import com.oneloneraven.deaftly.ui.theme.deaftlyColors

private val ThumbnailBarHeight = 6.dp
private val ThumbnailCardHeight = 22.dp
private val ThumbnailInset = 6.dp
private val GlyphSize = 22.dp
private const val ACCENT_BAR_FRACTION = 0.6f
private const val SKETCH_CARDS = 2

@Composable
internal fun ThemeThumbnail(
    mode: ThemeMode,
    highContrast: Boolean,
) {
    val light = deaftlyColors(dark = false, highContrast = highContrast)
    val dark = deaftlyColors(dark = true, highContrast = highContrast)
    when (mode) {
        ThemeMode.System -> {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(light.ground)
                val half =
                    Path().apply {
                        moveTo(size.width, 0f)
                        lineTo(size.width, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                drawPath(half, dark.ground)
                drawRoundRect(
                    color = light.accent,
                    topLeft = Offset(ThumbnailInset.toPx(), ThumbnailInset.toPx()),
                    size = Size(size.width * ACCENT_BAR_FRACTION, ThumbnailBarHeight.toPx()),
                    cornerRadius = CornerRadius(ThumbnailBarHeight.toPx() / 2),
                )
            }
        }

        ThemeMode.Light -> {
            ScreenSketch(light)
        }

        ThemeMode.Dark -> {
            ScreenSketch(dark)
        }
    }
}

@Composable
private fun ScreenSketch(colors: DeaftlyColors) {
    val bar = Deaftly.shapes.controlSmall
    Column(
        modifier = Modifier.fillMaxSize().background(colors.ground).padding(ThumbnailInset),
        verticalArrangement = Arrangement.spacedBy(ThumbnailInset),
    ) {
        Box(Modifier.fillMaxWidth(ACCENT_BAR_FRACTION).height(ThumbnailBarHeight).background(colors.accent, bar))
        repeat(SKETCH_CARDS) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(ThumbnailCardHeight)
                    .background(colors.surface, bar)
                    .border(1.dp, colors.line, bar),
            )
        }
    }
}

@Composable
internal fun SchemeThumbnail(scheme: ShowScheme) {
    val colours = scheme.colours
    val glyphSize = with(LocalDensity.current) { GlyphSize.toSp() }
    Box(modifier = Modifier.fillMaxSize().background(colours.background), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.settings_swatch_glyph),
            color = colours.text,
            fontSize = glyphSize,
            fontWeight = FontWeight.Medium,
        )
    }
}
