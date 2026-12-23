package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.ParticipantColours
import com.oneloneraven.deaftly.ui.theme.TouchTarget

private val ToolbarLine = 2.dp

@Composable
internal fun EntryToolbar(
    colours: ParticipantColours,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = TouchTarget)
                .toolbarEdge(colours.fill, Deaftly.colors.surface),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun VoiceBar(
    colours: ParticipantColours,
    mic: (@Composable () -> Unit)?,
) {
    EntryToolbar(colours) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(horizontal = Deaftly.spacing.space12)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8),
        ) {
            Icon(DeaftlyIcons.Mic, contentDescription = null, modifier = Modifier.size(ToolbarIcon), tint = Deaftly.colors.ink)
            Text(
                text = stringResource(R.string.chat_voice_on),
                style = MaterialTheme.typography.labelMedium,
                color = Deaftly.colors.ink,
            )
        }
        mic?.invoke()
    }
}

private fun Modifier.toolbarEdge(
    line: Color,
    fill: Color,
): Modifier =
    background(fill).drawWithContent {
        drawContent()
        drawRect(line, size = Size(size.width, ToolbarLine.toPx()))
    }
