package com.oneloneraven.deaftly.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private val IllustrationMinHeight = 240.dp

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
    OnPurple {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.weight(1f).widthIn(max = ContentMaxWidth)) {
                Box(modifier = Modifier.fillMaxWidth().padding(end = Deaftly.spacing.space8), contentAlignment = Alignment.CenterEnd) {
                    QuietTextButton(stringResource(if (fromHelp) R.string.close else R.string.tour_skip), onLeave)
                }
                HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
                    CardPage(cards[page]) { ThemeColours(themeColours) { TourIllustration(cards[page]) } }
                }
                Column(
                    modifier = Modifier.padding(Deaftly.spacing.space20),
                    verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
                ) {
                    ProgressDots(
                        count = cards.size,
                        current = current,
                        modifier = Modifier.fillMaxWidth(),
                        description = stringResource(R.string.tour_progress, current + 1, cards.size),
                    )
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
                    )
                }
            }
        }
    }
}

@Composable
private fun CardPage(
    card: TourCard,
    illustration: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Deaftly.spacing.space20),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space16),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = IllustrationMinHeight),
            contentAlignment = Alignment.Center,
        ) { illustration() }
        Text(
            text = stringResource(card.title),
            style = MaterialTheme.typography.headlineMedium,
            color = BrandWhite,
            modifier = Modifier.semantics { heading() },
        )
        Text(text = stringResource(card.body), style = MaterialTheme.typography.bodyLarge, color = BrandMist)
    }
}
