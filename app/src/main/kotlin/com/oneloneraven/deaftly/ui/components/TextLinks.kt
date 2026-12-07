package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val LinkMinHeight = 48.dp
private val LinkIconSize = 20.sp
private val LinkPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)

@Composable
fun NavigationLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextLink(text = text, onClick = onClick, modifier = modifier, trailing = DeaftlyIcons.ArrowRight)
}

@Composable
fun ActionLink(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextLink(text = text, onClick = onClick, modifier = modifier, leading = icon)
}

@Composable
private fun TextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    leading: ImageVector? = null,
    trailing: ImageVector? = null,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = LinkMinHeight),
        contentPadding = LinkPadding,
        colors = ButtonDefaults.textButtonColors(contentColor = Deaftly.colors.accent),
    ) {
        val iconSize = with(LocalDensity.current) { LinkIconSize.toDp() }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
            leading?.let { Icon(it, contentDescription = null, modifier = Modifier.size(iconSize)) }
            Text(text = text, style = MaterialTheme.typography.labelLarge)
            trailing?.let { Icon(it, contentDescription = null, modifier = Modifier.size(iconSize)) }
        }
    }
}
