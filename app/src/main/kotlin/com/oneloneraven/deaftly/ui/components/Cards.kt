package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private const val NO_BREAK_SPACE = " "
private val HubIconDiscSize = 64.dp
private val HubIconSize = 32.dp
private val HubInfoTarget = 48.dp
private val HubCardIconSize = 36.dp
private val HubCardOutline = 1.5.dp
private val HubHelpTab = 32.dp
private val HubHelpTabShape = RoundedCornerShape(bottomStart = 20.dp)
private val HubHelpGlyph = 18.dp
private val HubHelpGlyphInset = 7.dp
private val HubHelpTargetOutset = (HubInfoTarget - HubHelpTab) / 2
private val CardMinHeight = 48.dp
private val NavigationCardMinHeight = 72.dp
private val NavigationCardIconSize = 28.dp
private val NavigationCardChevronSize = 20.dp
private val AddIconSize = 22.sp
private val PinnedEdge = 8.dp
private val PinnedIconSize = 18.dp

@Composable
fun ListCard(
    title: String,
    preview: List<PreviewPart>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    customActions: List<CustomAccessibilityAction> = emptyList(),
    pinned: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = Deaftly.shapes.cardSmall
    val previewText = rememberPreview(preview)
    val edge = Deaftly.colors.accent
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = CardMinHeight)
                .clip(shape)
                .background(Deaftly.colors.surface, shape)
                .drawBehind { if (pinned != null) drawRect(edge, size = Size(PinnedEdge.toPx(), size.height)) }
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = onLongClickLabel,
                    onLongClick = onLongClick,
                    onClick = onClick,
                ).semantics {
                    this.customActions = customActions
                    if (pinned != null) stateDescription = pinned
                }.padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space8)) {
                if (pinned != null) {
                    Icon(
                        DeaftlyIcons.Pin,
                        contentDescription = null,
                        modifier = Modifier.size(PinnedIconSize),
                        tint = Deaftly.colors.accent,
                    )
                }
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = Deaftly.colors.ink)
            }
            Text(text = previewText, style = MaterialTheme.typography.bodySmall, color = Deaftly.colors.inkSecondary)
        }
        trailing?.invoke()
    }
}

@Composable
fun AddCard(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = Deaftly.shapes.cardSmall
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = CardMinHeight)
                .clip(shape)
                .background(Deaftly.colors.surface, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = Deaftly.spacing.space16, vertical = Deaftly.spacing.space14),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier =
                Modifier.size(
                    with(LocalDensity.current) {
                        AddIconSize.toDp()
                    },
                ),
            tint = Deaftly.colors.accentStrong,
        )
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = Deaftly.colors.accentStrong)
    }
}

@Composable
private fun rememberPreview(parts: List<PreviewPart>): AnnotatedString {
    val chipStyle =
        SpanStyle(
            color = Deaftly.colors.accentStrong,
            background = Deaftly.colors.accentSoft,
            fontWeight = FontWeight.Bold,
        )
    return remember(parts, chipStyle) {
        buildAnnotatedString {
            parts.forEach { part ->
                when (part) {
                    is PreviewPart.Plain -> {
                        append(part.text)
                    }

                    is PreviewPart.Placeholder -> {
                        withStyle(chipStyle) { append(NO_BREAK_SPACE + part.label + NO_BREAK_SPACE) }
                    }
                }
            }
        }
    }
}

@Composable
fun HubCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    infoLabel: String,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = Dp.Unspecified,
) {
    val shape = Deaftly.shapes.card
    val helpInteraction = remember { MutableInteractionSource() }
    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Deaftly.colors.accentSoft, shape)
                    .border(HubCardOutline, Deaftly.colors.cardOutline, shape),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (minHeight.isSpecified) Modifier.height(minHeight) else Modifier)
                        .clickable(role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = title }
                        .padding(Deaftly.spacing.space16),
            ) {
                Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(HubCardIconSize), tint = Deaftly.colors.accent)
                Spacer(Modifier.height(Deaftly.spacing.space12))
                if (minHeight.isSpecified) Spacer(Modifier.weight(1f))
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = Deaftly.colors.ink)
            }
            HelpLemon(helpInteraction, Modifier.align(Alignment.TopEnd))
        }
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = HubHelpTargetOutset, y = -HubHelpTargetOutset)
                    .size(HubInfoTarget)
                    .clickable(interactionSource = helpInteraction, indication = null, role = Role.Button, onClick = onInfo)
                    .semantics { contentDescription = infoLabel },
        )
    }
}

@Composable
fun NavigationCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = Deaftly.shapes.card
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = NavigationCardMinHeight)
                .clip(shape)
                .background(Deaftly.colors.accentSoft, shape)
                .border(HubCardOutline, Deaftly.colors.cardOutline, shape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space16),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(NavigationCardIconSize), tint = Deaftly.colors.accent)
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = Deaftly.colors.ink, modifier = Modifier.weight(1f))
        Icon(
            imageVector = DeaftlyIcons.Chevron,
            contentDescription = null,
            modifier = Modifier.size(NavigationCardChevronSize),
            tint = Deaftly.colors.inkSecondary,
        )
    }
}

@Composable
private fun HelpLemon(
    interactionSource: MutableInteractionSource,
    modifier: Modifier,
) {
    Box(
        modifier =
            modifier
                .size(HubHelpTab)
                .clip(HubHelpTabShape)
                .background(Deaftly.colors.accentTint)
                .indication(interactionSource, ripple()),
    ) {
        Icon(
            imageVector = DeaftlyIcons.Question,
            contentDescription = null,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = HubHelpGlyphInset, end = HubHelpGlyphInset)
                    .size(HubHelpGlyph),
            tint = Deaftly.colors.accent,
        )
    }
}

@Composable
fun HubIconDisc(icon: ImageVector) {
    Box(
        modifier = Modifier.size(HubIconDiscSize).background(Deaftly.colors.accentSoft, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(HubIconSize), tint = Deaftly.colors.accent)
    }
}
