package com.oneloneraven.deaftly.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.theme.BrandMist
import com.oneloneraven.deaftly.ui.theme.BrandWhite
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlinx.coroutines.launch

private val ContentMaxWidth = 560.dp
private val LandscapeMaxWidth = 960.dp
private val ScrollFadeHeight = 32.dp
private val IllustrationMinHeight = 240.dp
private const val TEXT_SHARE = 0.45f

enum class TourCard(
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
) {
    StartTyping(R.string.tour_start_typing_title, R.string.tour_start_typing_body),
    Templates(R.string.tour_templates_title, R.string.tour_templates_body),
    FaceToFace(R.string.tour_face_to_face_title, R.string.tour_face_to_face_body),
    SideBySide(R.string.tour_side_by_side_title, R.string.tour_side_by_side_body),
    Transcribe(R.string.tour_transcribe_title, R.string.tour_transcribe_body),
}

@Composable
fun TourScreen(
    fromHelp: Boolean,
    onLeave: () -> Unit,
    initialCard: TourCard = TourCard.StartTyping,
) {
    val cards = TourCard.entries
    val pager = rememberPagerState(initialPage = initialCard.ordinal) { cards.size }
    val scope = rememberCoroutineScope()
    val current = pager.currentPage
    val last = current == cards.lastIndex
    val themeColours = Deaftly.colors
    BackHandler(enabled = current > 0) { scope.launch { pager.animateScrollToPage(current - 1) } }
    val parts =
        TourParts(
            skip = { QuietTextButton(stringResource(if (fromHelp) R.string.close else R.string.tour_skip), onLeave) },
            dots = { modifier ->
                ProgressDots(
                    count = cards.size,
                    current = current,
                    modifier = modifier,
                    description = stringResource(R.string.tour_progress, current + 1, cards.size),
                )
            },
            next = { modifier ->
                YellowPillButton(
                    text =
                        stringResource(
                            when {
                                !last -> R.string.tour_next
                                fromHelp -> R.string.tour_done
                                else -> R.string.tour_set_up
                            },
                        ),
                    onClick = { if (last) onLeave() else scope.launch { pager.animateScrollToPage(current + 1) } },
                    modifier = modifier,
                )
            },
            illustration = { card -> ThemeColours(themeColours) { TourIllustration(card) } },
        )
    OnPurple {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (maxWidth > maxHeight) LandscapeTour(pager, parts) else PortraitTour(pager, parts)
        }
    }
}

private class TourParts(
    val skip: @Composable () -> Unit,
    val dots: @Composable (Modifier) -> Unit,
    val next: @Composable (Modifier) -> Unit,
    val illustration: @Composable (TourCard) -> Unit,
)

@Composable
private fun PortraitTour(
    pager: PagerState,
    parts: TourParts,
) {
    Column(modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth().padding(end = Deaftly.spacing.space8), contentAlignment = Alignment.CenterEnd) {
            parts.skip()
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val card = TourCard.entries[page]
            CardPage(card) { parts.illustration(card) }
        }
        Column(
            modifier = Modifier.padding(Deaftly.spacing.space20),
            verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
        ) {
            parts.dots(Modifier.fillMaxWidth())
            parts.next(Modifier)
        }
    }
}

@Composable
private fun LandscapeTour(
    pager: PagerState,
    parts: TourParts,
) {
    Column(modifier = Modifier.widthIn(max = LandscapeMaxWidth).fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth().padding(end = Deaftly.spacing.space8), contentAlignment = Alignment.CenterEnd) {
            parts.skip()
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            val card = TourCard.entries[page]
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = Deaftly.spacing.space20),
                horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
            ) {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { parts.illustration(card) }
                val scroll = rememberScrollState()
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .fadeWhileMoreBelow(scroll)
                            .verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16, Alignment.CenterVertically),
                ) { CardText(card) }
            }
        }
        Row(
            modifier = Modifier.padding(Deaftly.spacing.space20),
            horizontalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            parts.dots(Modifier.weight(1f))
            parts.next(Modifier.weight(1f))
        }
    }
}

@Composable
private fun CardPage(
    card: TourCard,
    illustration: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize().padding(horizontal = Deaftly.spacing.space20)) {
        val textMaxHeight = maxHeight * TEXT_SHARE
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).heightIn(min = IllustrationMinHeight),
                contentAlignment = Alignment.Center,
            ) { illustration() }
            val scroll = rememberScrollState()
            Column(
                modifier =
                    Modifier
                        .heightIn(max = textMaxHeight)
                        .fadeWhileMoreBelow(scroll)
                        .verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
            ) { CardText(card) }
        }
    }
}

@Composable
private fun CardText(card: TourCard) {
    Text(
        text = stringResource(card.title),
        style = MaterialTheme.typography.headlineMedium,
        color = BrandWhite,
        modifier = Modifier.semantics { heading() },
    )
    Text(text = stringResource(card.body), style = MaterialTheme.typography.bodyLarge, color = BrandMist)
}

private fun Modifier.fadeWhileMoreBelow(scroll: ScrollState): Modifier =
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen).drawWithContent {
        drawContent()
        if (scroll.canScrollForward) {
            val fade = ScrollFadeHeight.toPx()
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = size.height - fade, endY = size.height),
                blendMode = BlendMode.DstOut,
            )
        }
    }
