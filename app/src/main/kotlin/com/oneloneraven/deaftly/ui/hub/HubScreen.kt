package com.oneloneraven.deaftly.ui.hub

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.navigation.AppShortcut
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.ui.components.DeaftlyIconButton
import com.oneloneraven.deaftly.ui.components.HubCard
import com.oneloneraven.deaftly.ui.components.Wordmark
import com.oneloneraven.deaftly.ui.components.boldStringResource
import com.oneloneraven.deaftly.ui.components.spoken
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly

private data class HubOption(
    val label: Int,
    val help: Int,
    val icon: ImageVector,
    val route: Route,
)

private val showOptions =
    listOf(
        HubOption(R.string.hub_start_typing, R.string.hub_start_typing_help, DeaftlyIcons.Keyboard, Route.TypeShow),
        HubOption(R.string.hub_use_template, R.string.hub_use_template_help, DeaftlyIcons.TemplateBlank, Route.Templates),
    )

private val chatOptions =
    listOf(
        HubOption(R.string.hub_face_to_face, R.string.hub_face_to_face_help, DeaftlyIcons.FaceToFace, Route.FaceToFace),
        HubOption(R.string.hub_side_by_side, R.string.hub_side_by_side_help, DeaftlyIcons.SideBySide, Route.Chat()),
        HubOption(R.string.hub_transcribe, R.string.hub_transcribe_help, DeaftlyIcons.Transcribe, Route.Transcribe),
    )

private val savedChatsOption =
    HubOption(R.string.hub_saved_chats, R.string.hub_saved_chats_help, DeaftlyIcons.SavedChats, Route.SavedChats)

private val supportOptions =
    listOf(
        HubOption(R.string.hub_help, R.string.hub_help_help, DeaftlyIcons.Help, Route.Help),
        HubOption(R.string.hub_share, R.string.hub_share_help, DeaftlyIcons.Share, Route.Share),
    )

private val allOptions = showOptions + chatOptions + savedChatsOption + supportOptions

@Composable
fun HubScreen(
    onNavigate: (Route) -> Unit,
    hasSavedChats: Boolean = false,
    savedChatsLoaded: Boolean = true,
    showWelcome: Boolean = true,
    showSupport: Boolean = true,
    addToHomeScreen: ((Route) -> Unit)? = null,
) {
    var helpLabel by rememberSaveable { mutableStateOf<Int?>(null) }
    val helpOption = allOptions.firstOrNull { it.label == helpLabel }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding()) {
            Header(onSettings = { onNavigate(Route.Settings) })
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Deaftly.spacing.space20, vertical = Deaftly.spacing.space12),
                verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
            ) {
                if (showWelcome) {
                    Text(
                        text = stringResource(R.string.hub_welcome),
                        style = MaterialTheme.typography.bodyLarge,
                        color = Deaftly.colors.inkSecondary,
                        modifier = Modifier.spoken(stringResource(R.string.hub_welcome)),
                    )
                }
                if (savedChatsLoaded) {
                    HubCards(hasSavedChats, showSupport, onNavigate) { helpLabel = it.label }
                    if (showSupport) PatreonFooter()
                }
            }
        }
    }
    helpOption?.let { option ->
        HubHelpDialog(
            title = stringResource(option.label),
            help = boldStringResource(option.help),
            icon = option.icon,
            onStart = {
                helpLabel = null
                onNavigate(option.route)
            },
            onDismiss = { helpLabel = null },
            onAddToHomeScreen =
                addToHomeScreen?.takeIf { AppShortcut.forRoute(option.route) != null }?.let { add ->
                    {
                        helpLabel = null
                        add(option.route)
                    }
                },
        )
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(
                    start = Deaftly.spacing.space24,
                    top = Deaftly.spacing.space12,
                    end = Deaftly.spacing.space20,
                    bottom = Deaftly.spacing.space12,
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Wordmark(Modifier.weight(1f))
        DeaftlyIconButton(DeaftlyIcons.Settings, stringResource(R.string.route_settings), onClick = onSettings)
    }
}

@Composable
private fun HubCards(
    hasSavedChats: Boolean,
    showSupport: Boolean,
    onNavigate: (Route) -> Unit,
    onHelp: (HubOption) -> Unit,
) {
    EqualCardHeights(options = allOptions) { grid ->
        Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24)) {
            Group(R.string.hub_show_heading, showOptions, grid, onNavigate, onHelp)
            val chats = if (hasSavedChats) chatOptions + savedChatsOption else chatOptions
            Group(R.string.hub_chat_heading, chats, grid, onNavigate, onHelp)
            if (showSupport) Group(R.string.hub_support_heading, supportOptions, grid, onNavigate, onHelp)
        }
    }
}

@Composable
private fun EqualCardHeights(
    options: List<HubOption>,
    content: @Composable (CardGrid) -> Unit,
) {
    val gap = Deaftly.spacing.space12
    val padding = Deaftly.spacing.space16
    val titles = options.map { stringResource(it.label) }
    val labelStyle = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    SubcomposeLayout { constraints ->
        val halfWidth = (constraints.maxWidth - gap.roundToPx()) / 2
        val widestWord = titles.flatMap { it.split(' ') }.maxOf { measurer.measure(it, labelStyle).size.width }
        val perRow = if (widestWord <= halfWidth - 2 * padding.roundToPx()) 2 else 1
        val cardWidth = if (perRow == 2) halfWidth else constraints.maxWidth
        val titleWidth = Constraints(maxWidth = (cardWidth - 2 * padding.roundToPx()).coerceAtLeast(0))
        // Cards differ only in how far their title wraps, so one card is enough to find the height of them all.
        val tallestOption = options[titles.indices.maxBy { measurer.measure(titles[it], labelStyle, constraints = titleWidth).size.height }]
        val tallest =
            subcompose(ProbeSlot) { HubOptionCard(tallestOption, Modifier.clearAndSetSemantics {}) }
                .single()
                .measure(Constraints.fixedWidth(cardWidth))
                .height
        val body = subcompose(BodySlot) { content(CardGrid(tallest.toDp(), perRow)) }.map { it.measure(constraints) }
        layout(body.maxOf { it.width }, body.sumOf { it.height }) {
            var y = 0
            body.forEach {
                it.place(0, y)
                y += it.height
            }
        }
    }
}

private data class CardGrid(
    val cardHeight: Dp,
    val perRow: Int,
)

private data object ProbeSlot

private data object BodySlot

@Composable
private fun Group(
    heading: Int,
    options: List<HubOption>,
    grid: CardGrid,
    onNavigate: (Route) -> Unit,
    onHelp: (HubOption) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12)) {
        Text(
            text = stringResource(heading),
            style = MaterialTheme.typography.titleLarge,
            color = Deaftly.colors.ink,
            // Lines up with the wordmark, which the header insets 4 dp further than the cards.
            modifier = Modifier.padding(start = Deaftly.spacing.space4).semantics { heading() },
        )
        options.chunked(grid.perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space12)) {
                row.forEach { option ->
                    HubOptionCard(
                        option = option,
                        modifier = Modifier.weight(1f),
                        minHeight = grid.cardHeight,
                        onClick = { onNavigate(option.route) },
                        onInfo = { onHelp(option) },
                    )
                }
                if (row.size < grid.perRow) Spacer(Modifier.weight((grid.perRow - row.size).toFloat()))
            }
        }
    }
}

@Composable
private fun HubOptionCard(
    option: HubOption,
    modifier: Modifier = Modifier,
    minHeight: Dp = Dp.Unspecified,
    onClick: () -> Unit = {},
    onInfo: () -> Unit = {},
) {
    val title = stringResource(option.label)
    HubCard(
        title = title,
        icon = option.icon,
        onClick = onClick,
        infoLabel = stringResource(R.string.hub_info, title),
        onInfo = onInfo,
        modifier = modifier,
        minHeight = minHeight,
    )
}
