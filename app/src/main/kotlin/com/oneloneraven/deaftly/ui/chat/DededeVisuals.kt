package com.oneloneraven.deaftly.ui.chat

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.ui.components.reducedMotion
import com.oneloneraven.deaftly.ui.conversation.EntryLayout
import com.oneloneraven.deaftly.ui.conversation.EntryLine
import com.oneloneraven.deaftly.ui.conversation.LiveText
import com.oneloneraven.deaftly.ui.conversation.VoiceBar
import com.oneloneraven.deaftly.ui.conversation.chatTextStyle
import com.oneloneraven.deaftly.ui.conversation.labelled
import com.oneloneraven.deaftly.ui.theme.DededeColours
import com.oneloneraven.deaftly.ui.theme.colours

private val BannerShadow = 6.dp
private val BannerBorder = 4.dp
private val BannerIcon = 44.dp
private const val ICON_VIEWPORT = 24f
private const val BANNER_ICONS = 3

private class BannerLook(
    @StringRes val title: Int,
    val background: Color,
    val ink: Color,
    val icon: ImageVector,
)

private fun DededeBanner.look(): BannerLook =
    when (this) {
        DededeBanner.Breach -> BannerLook(R.string.dedede_breach, DededeColours.hazard, DededeColours.soot, WarningIcon)
        DededeBanner.CriticalMass -> BannerLook(R.string.dedede_critical_mass, DededeColours.meltdown, DededeColours.soot, RadiationIcon)
        DededeBanner.Exceeded -> BannerLook(R.string.dedede_exceeded, DededeColours.alarm, Color.White, SkullIcon)
    }

@Composable
internal fun DededeEntry(
    participant: Participant,
    layout: EntryLayout,
    live: String,
) {
    val colours = participant.colour.colours()
    val name = participant.labelled().displayName.orEmpty()
    val style = chatTextStyle(layout.textSize.sp).copy(textAlign = if (layout.onRight) TextAlign.End else TextAlign.Start)
    Column(modifier = Modifier.fillMaxWidth()) {
        EntryLine(name, colours, layout) { LiveText(stringResource(R.string.chat_message_from, name, live), live, style) }
        VoiceBar(colours, mic = null)
    }
}

internal fun Modifier.recordInto(layer: GraphicsLayer): Modifier =
    drawWithContent {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    }

@Composable
internal fun DededeOverlay(
    show: DededeShow,
    snapshot: GraphicsLayer,
    onClear: () -> Unit,
) {
    BackHandler(onBack = onClear)
    val clear = stringResource(R.string.dedede_clear)
    var shards by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(show.broken) {
        if (show.broken && snapshot.size != IntSize.Zero) shards = snapshot.toImageBitmap()
    }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = clear,
                    onClick = onClear,
                ).semantics { contentDescription = clear },
        contentAlignment = Alignment.Center,
    ) {
        shards?.let { Shatter(it, still = reducedMotion()) }
        AnimatedContent(
            targetState = show.banner,
            transitionSpec = { (slideInVertically { -it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut()) },
            label = "dedede banner",
        ) { banner -> if (banner != null) DededeBannerCard(banner) }
    }
}

@Composable
internal fun DededeBannerCard(banner: DededeBanner) {
    val look = banner.look()
    val title = stringResource(look.title)
    Box(modifier = Modifier.padding(horizontal = 18.dp).padding(end = BannerShadow, bottom = BannerShadow)) {
        Box(modifier = Modifier.matchParentSize().offset(BannerShadow, BannerShadow).background(Color.Black))
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(look.background)
                    .border(BannerBorder, look.ink)
                    .padding(horizontal = 10.dp, vertical = 14.dp)
                    .clearAndSetSemantics {
                        contentDescription = title.replace('\n', ' ')
                        liveRegion = LiveRegionMode.Assertive
                    },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                color = look.ink,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                lineHeight = 28.sp,
                letterSpacing = 2.sp,
                textAlign = TextAlign.Center,
            )
            Row(modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                repeat(BANNER_ICONS) { Icon(look.icon, contentDescription = null, modifier = Modifier.size(BannerIcon), tint = look.ink) }
            }
        }
    }
}

private fun filledIcon(
    name: String,
    path: String,
): ImageVector =
    ImageVector
        .Builder(name, ICON_VIEWPORT.dp, ICON_VIEWPORT.dp, ICON_VIEWPORT, ICON_VIEWPORT)
        .addPath(PathParser().parsePathString(path).toNodes(), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Color.Black))
        .build()

private val WarningIcon =
    filledIcon(
        "Warning",
        "M12 1.5L.8 21.5h22.4zM10.8 8h2.4l-.4 7.5h-1.6zM12 16.95a1.35 1.35 0 1 0 0 2.7 1.35 1.35 0 1 0 0-2.7z",
    )

private val RadiationIcon =
    filledIcon(
        "Radiation",
        "M10.3 9.06L6.75 2.91A10.5 10.5 0 0 1 17.25 2.91L13.7 9.06A3.4 3.4 0 0 0 10.3 9.06z" +
            " M15.4 12L22.5 12A10.5 10.5 0 0 1 17.25 21.09L13.7 14.94A3.4 3.4 0 0 0 15.4 12z" +
            " M10.3 14.94L6.75 21.09A10.5 10.5 0 0 1 1.5 12L8.6 12A3.4 3.4 0 0 0 10.3 14.94z" +
            " M12 9.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 1 0 0-4.4z",
    )

private val SkullIcon =
    filledIcon(
        "Skull",
        "M12 1.5a9 9 0 0 0-9 9c0 3 1.4 5.3 3.5 6.6V21a1.5 1.5 0 0 0 1.5 1.5h8a1.5 1.5 0 0 0 1.5-1.5v-3.9" +
            " c2.1-1.3 3.5-3.6 3.5-6.6a9 9 0 0 0-9-9z" +
            " M8.6 8.2a2.4 2.4 0 1 0 0 4.8 2.4 2.4 0 1 0 0-4.8zM15.4 8.2a2.4 2.4 0 1 0 0 4.8 2.4 2.4 0 1 0 0-4.8z" +
            " M12 13.4l-1.3 2.4h2.6zM9.4 19h1.2v3.5H9.4zM13.4 19h1.2v3.5h-1.2z",
    )
