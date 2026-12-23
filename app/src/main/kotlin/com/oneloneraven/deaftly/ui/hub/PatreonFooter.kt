package com.oneloneraven.deaftly.ui.hub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.rememberExternalLinks
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget

internal const val PATREON_URL = "https://www.patreon.com/oneloneraven"
private const val PATREON_DISPLAY = "patreon.com/oneloneraven"

private val HeartSize = 22.dp

@Composable
internal fun PatreonFooter() {
    val links = rememberExternalLinks()
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = Deaftly.spacing.space24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = Deaftly.spacing.space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
        ) {
            HorizontalDivider(color = Deaftly.colors.lineStrong, modifier = Modifier.weight(1f))
            Icon(DeaftlyIcons.Heart, contentDescription = null, tint = Deaftly.colors.accent, modifier = Modifier.size(HeartSize))
            HorizontalDivider(color = Deaftly.colors.lineStrong, modifier = Modifier.weight(1f))
        }
        Text(
            text = stringResource(R.string.hub_patreon_body),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkMuted,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = { links.openUri(PATREON_URL) }, modifier = Modifier.heightIn(min = TouchTarget)) {
            Text(
                text = PATREON_DISPLAY,
                style = MaterialTheme.typography.labelLarge,
                color = Deaftly.colors.accent,
                textDecoration = TextDecoration.Underline,
                textAlign = TextAlign.Center,
            )
        }
    }
}
