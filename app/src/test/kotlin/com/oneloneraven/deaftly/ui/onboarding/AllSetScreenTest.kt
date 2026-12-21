package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class AllSetScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var started = 0

    private fun show() {
        composeRule.setContent { AppTheme { AllSetScreen(onStart = { started++ }) } }
        composeRule.waitForIdle()
    }

    @Test
    fun showsTheClosingConversationWithNoSkip() {
        show()

        listOf(
            "It's called Deaftly, and it's all set up.",
            "Great, let's talk!",
            "deaftly",
            "You're all set.",
            "by One Lone Raven",
            "Start",
        ).forEach { composeRule.onNodeWithText(it).assertExists() }
        composeRule.onNodeWithText("Skip").assertDoesNotExist()
    }

    @Test
    fun theAllSetScreenPassesAccessibilityChecks() {
        composeRule.enableAccessibilityChecks()
        show()

        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun startLeavesOnlyOnceTheExitHasPlayed() {
        show()
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithText("Start").performClick()
        composeRule.mainClock.advanceTimeBy(500)
        assertEquals(0, started)

        composeRule.onNodeWithText("Start").performClick()
        composeRule.mainClock.advanceTimeBy(1_000)
        assertEquals(1, started)
    }
}
