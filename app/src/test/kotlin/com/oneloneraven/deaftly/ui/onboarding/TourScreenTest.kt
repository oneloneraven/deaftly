package com.oneloneraven.deaftly.ui.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class TourScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var leaves = 0

    private fun show(fromHelp: Boolean = false) {
        composeRule.enableAccessibilityChecks()
        composeRule.setContent { AppTheme { TourScreen(fromHelp = fromHelp, onLeave = { leaves++ }) } }
        composeRule.waitForIdle()
    }

    private fun next() {
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test
    fun theFirstCardIntroducesStartTyping() {
        show()

        composeRule.onNodeWithText("Start typing").assertExists()
        composeRule
            .onNodeWithText("Type what you want to say, then show it full screen in large, clear text for the other person to read.")
            .assertExists()
        composeRule.onNodeWithContentDescription("Card 1 of 5").assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun nextWalksThroughEveryCardAndTheLastSetsUp() {
        show()

        listOf("Templates", "Face to face", "Side by side", "Transcribe").forEachIndexed { index, title ->
            next()
            composeRule.onNodeWithText(title).assertExists()
            composeRule.onNodeWithContentDescription("Card ${index + 2} of 5").assertExists()
            composeRule.onRoot().tryPerformAccessibilityChecks()
        }
        composeRule.onNodeWithText("Next").assertDoesNotExist()
        composeRule.onNodeWithText("Set up").performClick()

        assertEquals(1, leaves)
    }

    @Test
    fun skipLeavesFromAnyCard() {
        show()
        next()

        composeRule.onNodeWithText("Skip").assertHasClickAction().performClick()

        assertEquals(1, leaves)
    }

    @Test
    fun backGoesToThePreviousCard() {
        show()
        next()

        pressBack()

        composeRule.onNodeWithText("Start typing").assertExists()
        assertEquals(0, leaves)
    }

    @Test
    fun fromHelpTheTourClosesAndEndsWithDone() {
        show(fromHelp = true)

        composeRule.onNodeWithText("Skip").assertDoesNotExist()
        composeRule.onNodeWithText("Close").assertExists()
        repeat(TourCard.entries.size - 1) { next() }
        composeRule.onNodeWithText("Set up").assertDoesNotExist()
        composeRule.onNodeWithText("Done").performClick()

        assertEquals(1, leaves)
    }

    @Test
    @Config(qualifiers = "en-rGB-w780dp-h360dp-land", fontScale = 2f)
    fun aLongSentenceInLandscapeScrollsIntoView() {
        show()
        val text = composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))

        fun range() = text.fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange]

        assertEquals(0f, range().value())
        assertTrue(range().maxValue() > 0f)
        composeRule.onNodeWithText(TYPE_BODY).performScrollTo()

        assertTrue(range().value() > 0f)
    }

    private companion object {
        const val TYPE_BODY = "Type what you want to say, then show it full screen in large, clear text for the other person to read."
    }
}
