package com.oneloneraven.deaftly

import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val LOAD_TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = composeRule.activity.getString(id)

    private fun waitForText(value: String) {
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(value).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun showsTheHubOpensAChatAndEndsItBackToTheHub() {
        val sideBySide = text(R.string.hub_side_by_side)
        val skipWelcome = text(R.string.welcome_skip)
        val skipSetup = text(R.string.setup_skip)
        val start = text(R.string.all_set_start)
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(sideBySide).fetchSemanticsNodes().isNotEmpty() ||
                composeRule.onAllNodesWithText(skipWelcome).fetchSemanticsNodes().isNotEmpty()
        }
        if (composeRule.onAllNodesWithText(skipWelcome).fetchSemanticsNodes().isNotEmpty()) {
            composeRule.onNodeWithText(skipWelcome).performClick()
            waitForText(skipSetup)
            composeRule.onNodeWithText(skipSetup).performClick()
            waitForText(start)
            composeRule.onNodeWithText(start).performClick()
            waitForText(sideBySide)
        }

        composeRule.onNodeWithText(sideBySide).performClick()
        waitForText(text(R.string.chat_empty))

        composeRule.onNodeWithContentDescription(text(R.string.chat_end)).performClick()
        waitForText(sideBySide)
        composeRule.onNodeWithText(text(R.string.chat_empty)).assertDoesNotExist()
    }
}
