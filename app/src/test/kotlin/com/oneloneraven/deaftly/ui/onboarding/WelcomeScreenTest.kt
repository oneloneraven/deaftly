package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class WelcomeScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var started = 0
    private var skipped = 0

    private fun show() {
        composeRule.setContent { AppTheme { WelcomeScreen(onGetStarted = { started++ }, onSkip = { skipped++ }) } }
    }

    @Test
    fun everythingCanBeReadBeforeTheAnimationEnds() {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeByFrame()

        listOf(
            "Hi! I'm deaf. I'm going to use this app to talk to you.",
            "Amazing! It looks really useful, what's it called?",
            "deaftly",
            "Communicate with hearing people quickly and easily.",
            "by One Lone Raven",
            "Get started",
            "Skip",
        ).forEach { composeRule.onNodeWithText(it).assertExists() }
    }

    @Test
    fun theWelcomePassesAccessibilityChecks() {
        composeRule.enableAccessibilityChecks()
        show()
        composeRule.waitForIdle()

        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun theButtonsCannotBeTappedBeforeTheyAppear() {
        composeRule.mainClock.autoAdvance = false
        show()
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.onNodeWithText("Skip").performClick()
        composeRule.onNodeWithText("Get started").performClick()
        assertEquals(0 to 0, started to skipped)

        composeRule.mainClock.advanceTimeBy(3_000)
        composeRule.onNodeWithText("Get started").performClick()
        assertEquals(1 to 0, started to skipped)
    }

    @Test
    fun getStartedStartsTheTour() {
        show()

        composeRule.onNodeWithText("Get started").assertHasClickAction().performClick()

        assertEquals(1 to 0, started to skipped)
    }

    @Test
    fun skipSkipsToSetup() {
        show()

        composeRule.onNodeWithText("Skip").assertHasClickAction().performClick()

        assertEquals(0 to 1, started to skipped)
    }
}
