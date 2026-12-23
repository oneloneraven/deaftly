package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val RingWidth = 3.dp

/** Outlines a control while a keyboard or switch is on it. Goes before the modifier that makes it focusable. */
@Composable
fun Modifier.focusRing(
    shape: Shape,
    colour: Color = Deaftly.colors.accentStrong,
): Modifier {
    var focused by remember { mutableStateOf(false) }
    return onFocusChanged { focused = it.isFocused }.then(if (focused) Modifier.border(RingWidth, colour, shape) else Modifier)
}
