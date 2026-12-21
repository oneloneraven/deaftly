package com.oneloneraven.deaftly.navigation

import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.MainActivity
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.chat.isParticipantNameField
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LOAD_TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class BackStackRestorationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun text(id: Int) = composeRule.activity.getString(id)

    private fun text(
        id: Int,
        vararg args: Any,
    ) = composeRule.activity.getString(id, *args)

    private fun skipWelcome() {
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text(R.string.welcome_get_started)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(text(R.string.welcome_skip)).performClick()
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text(R.string.setup_skip)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun skipSetup() {
        skipWelcome()
        composeRule.onNodeWithText(text(R.string.setup_skip)).performClick()
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text(R.string.all_set_start)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(text(R.string.all_set_start)).performClick()
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text(R.string.hub_side_by_side)).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun setupSurvivesRecreationUntilItIsLeft() {
        skipWelcome()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText(text(R.string.setup_about_you_title)).assertExists()
        composeRule.onNodeWithText(text(R.string.hub_side_by_side)).assertDoesNotExist()
    }

    @Test
    fun theBackStackSurvivesRecreation() {
        skipSetup()
        composeRule.onNodeWithContentDescription(text(R.string.route_settings)).performClick()
        composeRule.onNodeWithText(text(R.string.settings_appearance_heading)).performClick()
        composeRule.onNodeWithText(text(R.string.settings_high_contrast)).assertExists()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithText(text(R.string.settings_high_contrast)).assertExists()
        composeRule.onNodeWithContentDescription(text(R.string.back)).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(text(R.string.close)).assertExists()
    }

    @Test
    fun theChatParticipantsSurviveRecreation() {
        skipSetup()
        composeRule.onNodeWithText(text(R.string.hub_side_by_side)).performClick()
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
            composeRule.onAllNodesWithText(text(R.string.chat_empty)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithContentDescription(text(R.string.chat_setup)).performClick()
        composeRule.onAllNodes(isParticipantNameField)[1].performTextInput("Sam")
        composeRule.onNodeWithText(text(R.string.participants_done)).performClick()

        composeRule.activityRule.scenario.recreate()

        composeRule.onNodeWithContentDescription(text(R.string.chat_setup)).performClick()
        composeRule.onAllNodes(isParticipantNameField)[1].assertTextContains("Sam")
    }
}
