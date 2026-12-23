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
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget

private val LinkIconSize = 20.sp
private val LinkPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)

@Composable
fun ActionLink(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = TouchTarget),
        contentPadding = LinkPadding,
        colors = ButtonDefaults.textButtonColors(contentColor = Deaftly.colors.accent),
    ) {
        val iconSize = with(LocalDensity.current) { LinkIconSize.toDp() }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
