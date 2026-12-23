package com.oneloneraven.deaftly.ui.help

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.feedback.FeedbackKind
import com.oneloneraven.deaftly.help.HelpRepository
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private val titlesInOrder =
    listOf(
        "Quick start",
        "Installing and updating",
        "Templates",
        "Show and Type & show",
        "Face to face",
        "Side by side",
        "Reading text with the camera",
        "Settings",
        "Troubleshooting",
        "Licences",
    )

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class HelpScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val repository = HelpRepository(ApplicationProvider.getApplicationContext<Context>().assets)
    private val opened = mutableListOf<String>()
    private val feedback = mutableListOf<FeedbackKind>()
    private val reports = mutableListOf<String>()
    private var tours = 0
    private val externalLinks = mutableListOf<String>()
    private val external =
        object : UriHandler {
            override fun openUri(uri: String) {
                externalLinks += uri
            }
        }

    @Before
    fun setUp() {
        composeRule.enableAccessibilityChecks()
    }

    private fun isHeading() = SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading)

    private fun showTopics() {
        composeRule.setContent {
            AppTheme {
                HelpTopicsScreen(
                    repository,
                    onOpen = { opened += it },
                    onClose = {},
                    onFeedback = { feedback += it },
                    onTour = { tours++ },
                )
            }
        }
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) { composeRule.onAllNodesWithText("Quick start").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun showPage(
        slug: String,
        waitFor: String,
        onBack: () -> Unit = {},
    ) {
        composeRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides external) {
                AppTheme { HelpPageScreen(slug, repository, onOpenTopic = { opened += it }, onReport = { reports += it }, onBack = onBack) }
            }
        }
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) { composeRule.onAllNodesWithText(waitFor).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aPageThatDoesNotExistSaysSoAndOffersAWayBack() {
        var backs = 0
        showPage("no-such-page", "This help page can’t be found. Go back to see all the help pages.") { backs++ }

        composeRule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
    }

    @Test
    fun aPageThatDoesNotExistCanBeReportedWithItsNameFilledIn() {
        showPage("no-such-page", "Report an issue")

        composeRule.onNodeWithText("Report an issue").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(listOf("The help page “no-such-page” can’t be found."), reports)
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun theTopicsAreListedInOrderUnderAHelpHeading() {
        showTopics()

        composeRule.onNode(hasText("Help").and(isHeading())).assertExists()
        val tops =
            titlesInOrder.map {
                composeRule
                    .onNodeWithText(it)
                    .fetchSemanticsNode()
                    .boundsInRoot.top
            }
        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun everyTopicIsAFullSizeButton() {
        showTopics()

        titlesInOrder.forEach {
            composeRule.onNodeWithText(it).assertHasClickAction().assertHeightIsAtLeast(48.dp)
        }
    }

    @Test
    fun getInTouchFollowsTheTopicsAndOpensEachForm() {
        showTopics()

        composeRule.onNode(hasText("Get in touch").and(isHeading())).assertExists()
        composeRule
            .onNodeWithText("Report an issue")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.onNodeWithText("Tell us what you think").performScrollTo().performClick()

        assertEquals(listOf(FeedbackKind.Issue, FeedbackKind.Feedback), feedback)
    }

    @Test
    fun theTourComesFirstAndOpensTheTour() {
        showTopics()

        val tour = composeRule.onNodeWithText("Take the tour").assertHasClickAction().assertHeightIsAtLeast(48.dp)
        assertTrue(
            tour.fetchSemanticsNode().boundsInRoot.top <
                composeRule
                    .onNodeWithText("Quick start")
                    .fetchSemanticsNode()
                    .boundsInRoot.top,
        )
        tour.performClick()

        assertEquals(1, tours)
    }

    @Test
    fun tappingATopicOpensItsPage() {
        showTopics()

        composeRule.onNodeWithText("Templates").performClick()

        assertEquals(listOf("templates"), opened)
    }

    @Test
    fun theTopicsPassAccessibilityChecks() {
        showTopics()

        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun aPageShowsItsContentWithHeadingsAsHeadings() {
        showPage("templates", waitFor = "Using a template")

        composeRule.onNode(hasText("Templates").and(isHeading())).assertExists()
        composeRule.onNode(hasText("Using a template").and(isHeading())).assertExists()
    }

    @Test
    fun theLicencesPageShowsOurLicenceAndTheWordListNotices() {
        showPage("licences", waitFor = "Deaftly's licence")

        composeRule.onNode(hasText("Deaftly's licence").and(isHeading())).assertExists()
        listOf("SCOWL licence", "VarCon licence").forEach {
            composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(it).and(isHeading()))
        }
    }

    @Test
    fun aPagePassesAccessibilityChecks() {
        showPage("templates", waitFor = "Using a template")

        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun backCallsBack() {
        var backs = 0
        showPage("templates", waitFor = "Using a template", onBack = { backs++ })

        composeRule.onNodeWithContentDescription("Back").performClick()

        assertEquals(1, backs)
    }

    private fun clickLink(
        containing: String,
        linkText: String,
    ) {
        val node = composeRule.onNode(hasText(containing, substring = true))
        val config = node.fetchSemanticsNode().config
        val offset = config[SemanticsProperties.Text].joinToString("") { it.text }.indexOf(linkText)
        val layouts = mutableListOf<TextLayoutResult>()
        check(config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) == true)
        val target = layouts.first().getBoundingBox(offset + 1).center
        node.performTouchInput { click(target) }
    }

    @Test
    fun anInternalLinkOpensThatPage() {
        showPage("templates", waitFor = "Using a template")

        clickLink("See Reading text", "Reading text with the camera")

        assertEquals(listOf("camera"), opened)
        assertEquals(emptyList(), externalLinks)
    }

    @Test
    fun anHttpsLinkGoesToTheSystemUriHandler() {
        showPage("installing-and-updating", waitFor = "Installing and updating")

        clickLink("open the download page", "download page")

        assertEquals(listOf("https://deaftly.com/download/"), externalLinks)
        assertEquals(emptyList(), opened)
    }
}

private const val LOAD_TIMEOUT_MILLIS = 10_000L
