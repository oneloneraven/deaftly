package com.oneloneraven.deaftly.ui.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class SetupScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val settings = FakeSettingsRepository()
    private var leaves = 0

    @Before
    fun setUp() {
        composeRule.enableAccessibilityChecks()
        val viewModel = SetupViewModel(settings, SavedStateHandle())
        composeRule.setContent { AppTheme { SetupScreen(viewModel, onLeave = { leaves++ }) } }
        composeRule.waitForIdle()
    }

    private fun toChats() {
        composeRule.onNodeWithText("Next").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun aboutYouAsksForTheNamesSettingsUses() {
        composeRule.onNodeWithText("Step 1 of 2").assertExists()
        composeRule.onNodeWithText("About you").assertExists()
        composeRule.onNodeWithText("Used to fill in your name on templates.").assertExists()
        composeRule.onNode(hasSetTextAction() and hasText("Full legal name")).assertDoesNotExist()

        composeRule.onNodeWithText("My legal name is different").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and hasText("Full legal name")).assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun nextSavesTheNames() {
        composeRule.onNode(hasSetTextAction() and hasText("First name")).performTextInput("Amara")
        composeRule.onNode(hasSetTextAction() and hasText("Last name")).performTextInput("Okafor")

        toChats()

        assertEquals(PersonalNames(firstName = "Amara", lastName = "Okafor"), settings.savedNames)
        composeRule.onNodeWithText("Step 2 of 2").assertExists()
    }

    @Test
    fun skippingLeavesWithoutSaving() {
        composeRule.onNode(hasSetTextAction() and hasText("First name")).performTextInput("Amara")

        composeRule.onNodeWithText("Skip for now").performClick()
        composeRule.waitForIdle()

        assertEquals(1, leaves)
        assertEquals(PersonalNames(), settings.savedNames)
    }

    @Test
    fun chatsShowsThePreviewAboveBothColours() {
        toChats()

        composeRule.onNodeWithText("Chats").assertExists()
        composeRule.onNodeWithContentDescription("Preview: your messages in Indigo, theirs in Orange").assertExists()
        composeRule.onNodeWithText("You").assertExists()
        composeRule.onNodeWithText("The other person").assertExists()
        composeRule.onAllNodesWithContentDescription("Indigo")[0].assertIsSelected()
        composeRule.onRoot().tryPerformAccessibilityChecks()

        composeRule.onAllNodesWithContentDescription("Blue")[0].performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("Preview: your messages in Blue, theirs in Orange").assertExists()
    }

    @Test
    fun usingTheFirstNameHidesTheChatName() {
        toChats()
        composeRule.onNode(hasSetTextAction() and hasContentDescription("Chat name")).assertExists()

        composeRule.onNodeWithText("Use my first name in chats").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and hasContentDescription("Chat name")).assertDoesNotExist()
    }

    @Test
    fun backOnChatsReturnsToAboutYou() {
        toChats()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("About you").assertExists()
        assertEquals(0, leaves)
    }

    @Test
    fun finishSavesTheChatChoicesAndLeaves() {
        toChats()
        composeRule.onNode(hasSetTextAction() and hasContentDescription("Chat name")).performTextInput("Kez")
        composeRule.onAllNodesWithContentDescription("Gold")[1].performScrollTo().performClick()

        composeRule.onNodeWithText("Finish").performClick()
        composeRule.waitForIdle()

        assertEquals(ChatProfile("Kez", ColourRole.Indigo, ColourRole.Gold), settings.saved)
        assertEquals(1, leaves)
    }
}
