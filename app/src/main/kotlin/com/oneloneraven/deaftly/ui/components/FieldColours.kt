package com.oneloneraven.deaftly.ui.components

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.oneloneraven.deaftly.ui.theme.Deaftly

@Composable
internal fun fieldColours(container: Color): TextFieldColors {
    val c = Deaftly.colors
    return OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.ink,
        unfocusedTextColor = c.ink,
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        errorContainerColor = container,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.outline,
        errorBorderColor = c.error,
        focusedLabelColor = c.accentStrong,
        unfocusedLabelColor = c.inkMuted,
        errorLabelColor = c.error,
        focusedPlaceholderColor = c.inkMuted,
        unfocusedPlaceholderColor = c.inkMuted,
        focusedSupportingTextColor = c.inkSecondary,
        unfocusedSupportingTextColor = c.inkSecondary,
        errorSupportingTextColor = c.error,
        focusedLeadingIconColor = c.accentStrong,
        unfocusedLeadingIconColor = c.inkMuted,
        focusedTrailingIconColor = c.inkMuted,
        unfocusedTrailingIconColor = c.inkMuted,
        cursorColor = c.accent,
    )
}
