package com.oneloneraven.deaftly.ui.accessibility

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import com.oneloneraven.deaftly.core.contrast.WcagContrast

private const val LARGE_SP = 24f
private const val LARGE_BOLD_SP = 18.66f
private const val BOLD = 700

// Below this share of the pixels, the background is a gradient or a picture, so there's no one colour to compare with.
private const val SOLID_SHARE = 0.4

internal fun View.picture(): Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

internal fun textFaults(
    owner: SemanticsOwner,
    picture: Bitmap,
): List<String> =
    owner
        .visibleNodes(mergingEnabled = false)
        .filter { it.enabled }
        .mapNotNull { node -> node.textLayout()?.let { faintFault(it, node.boundsInRoot, picture) } }

private fun SemanticsNode.textLayout(): TextLayoutResult? {
    val layouts = mutableListOf<TextLayoutResult>()
    val found = config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(layouts) == true
    return layouts.firstOrNull()?.takeIf { found && it.layoutInput.text.isNotBlank() }
}

private fun faintFault(
    layout: TextLayoutResult,
    bounds: Rect,
    picture: Bitmap,
): String? {
    val style = layout.layoutInput.style
    val ink = style.color.takeOrElse { Color.Black }
    val behind = backgroundOf(picture, bounds, ink) ?: return null
    val inks =
        listOf(ink to behind) +
            layout.layoutInput.text.spanStyles
                .map { it.item.colours(ink, behind) }
    val faintest = inks.minOf { (text, back) -> WcagContrast.contrastRatio(text.compositeOver(back).toArgb(), back.toArgb()) }
    val needed = if (layout.isLarge()) WcagContrast.AA_LARGE_TEXT else WcagContrast.AA_NORMAL_TEXT
    return if (faintest < needed) "\"${layout.layoutInput.text}\" has a contrast of %.2f and needs $needed".format(faintest) else null
}

private fun SpanStyle.colours(
    ink: Color,
    behind: Color,
): Pair<Color, Color> = color.takeOrElse { ink } to if (background.isSpecified) background.compositeOver(behind) else behind

private fun TextLayoutResult.isLarge(): Boolean {
    val size = layoutInput.style.fontSize.value
    return size >= LARGE_SP || (size >= LARGE_BOLD_SP && (layoutInput.style.fontWeight?.weight ?: 0) >= BOLD)
}

private fun backgroundOf(
    picture: Bitmap,
    bounds: Rect,
    ink: Color,
): Color? {
    val pixels = picture.pixelsIn(bounds)
    val others = pixels.filter { it != ink.toArgb() }.groupingBy { it }.eachCount()
    val (colour, count) = others.maxByOrNull { it.value } ?: return ink.takeIf { pixels.isNotEmpty() && ink.alpha == 1f }
    return Color(colour).takeIf { it.alpha == 1f && count >= others.values.sum() * SOLID_SHARE }
}

private fun Bitmap.pixelsIn(bounds: Rect): List<Int> {
    val left = bounds.left.toInt().coerceIn(0, width)
    val top = bounds.top.toInt().coerceIn(0, height)
    val across = bounds.right.toInt().coerceIn(left, width) - left
    val down = bounds.bottom.toInt().coerceIn(top, height) - top
    val pixels = IntArray(across * down)
    if (pixels.isNotEmpty()) getPixels(pixels, 0, across, left, top, across, down)
    return pixels.asList()
}
