package com.oneloneraven.deaftly.ui.hub

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

internal const val PATREON_URL = "https://www.patreon.com/oneloneraven"

private val LinkMinHeight = 48.dp
private val HeartSize = 22.dp

@Composable
internal fun PatreonFooter() {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8),
    ) {
        HorizontalDivider(color = Deaftly.colors.line, modifier = Modifier.padding(bottom = Deaftly.spacing.space12))
        Icon(DeaftlyIcons.Heart, contentDescription = null, tint = Deaftly.colors.accent, modifier = Modifier.size(HeartSize))
        Text(
            text = stringResource(R.string.hub_patreon_body),
            style = MaterialTheme.typography.bodySmall,
            color = Deaftly.colors.inkMuted,
            textAlign = TextAlign.Center,
        )
        TextButton(onClick = { openPatreon(uriHandler) }, modifier = Modifier.heightIn(min = LinkMinHeight)) {
            Text(
                text = stringResource(R.string.hub_patreon_link),
                style = MaterialTheme.typography.labelLarge,
                color = Deaftly.colors.accent,
                textDecoration = TextDecoration.Underline,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun openPatreon(uriHandler: UriHandler) {
    try {
        uriHandler.openUri(PATREON_URL)
    } catch (ignored: ActivityNotFoundException) {
        // Without a browser there's nowhere to send them, and a crash on the hub is worse than a dead link.
    }
}
