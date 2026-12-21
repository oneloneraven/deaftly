package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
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
class ParticipantsSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var conversation by mutableStateOf(Conversation(Participant.defaultA(), Participant.defaultB()))
    private var done = 0
    private var firstName by mutableStateOf<String?>(null)
    private var differentNames = 0
    private var markingOpened = 0

    @Before
    fun enableChecks() {
        composeRule.enableAccessibilityChecks()
    }

    private fun show(initial: Conversation = conversation) {
        conversation = initial
        composeRule.setContent {
            AppTheme {
                Surface {
                    Column {
                        ParticipantsSheetContent(
                            conversation = conversation,
                            onChange = { conversation = conversation.withParticipant(it) },
                            onDone = { done++ },
                            firstNameInChats = firstName,
                            onUseDifferentName = {
                                differentNames++
                                firstName = null
                                conversation = conversation.withParticipant(conversation.participantA.copy(name = "Mira"))
                            },
                            onOpenVoiceTyping = { markingOpened++ },
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun swatches(name: String) = composeRule.onAllNodesWithContentDescription(name)

    @Test
    fun offersAnOptionalNameAndEveryColourToBothPeopleAndSaysWhatBlankMeans() {
        show()

        composeRule.onAllNodesWithText("Chat name").assertCountEquals(2)
        composeRule
            .onNodeWithText("Make it yours with a nickname, sign name/emoji, or initials. Shown as \u201cMe\u201d if left blank.")
            .assertExists()
        composeRule
            .onNodeWithText("A name for the other person in the chat and the saved chats list. Shown as \u201cThem\u201d if left blank.")
            .assertExists()
        listOf("Indigo", "Orange", "Green", "Red", "Blue").forEach { swatches(it).assertCountEquals(2) }
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun explainsThatTheOtherPersonsColourHereOnlyAffectsThisChat() {
        show()

        composeRule
            .onNodeWithText("Changing the colour here only affects this chat. New chats start with the colour set in Settings.")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun showsTheFirstNameInUseWithAWayToUseADifferentName() {
        firstName = "Amira"
        show(Conversation(Participant.defaultA("Amira"), Participant.defaultB()))

        composeRule.onNodeWithText("Amira").assertExists()
        composeRule.onNodeWithText("Your first name, from Settings").assertExists()
        composeRule.onAllNodes(hasSetTextAction()).assertCountEquals(1)
        composeRule.onRoot().tryPerformAccessibilityChecks()

        composeRule.onNodeWithText("Change").performClick()

        assertEquals(1, differentNames)
        composeRule.onAllNodes(hasSetTextAction())[0].assert(hasText("Mira"))
    }

    @Test
    fun typingANameSetsThatPersonsName() {
        show()

        composeRule.onAllNodes(hasSetTextAction())[1].performTextInput("Sam")

        assertEquals("Sam", conversation.participantB.name)
        assertEquals(null, conversation.participantA.name)
    }

    @Test
    fun clearingANameReturnsToTheDefault() {
        show(Conversation(Participant.defaultA("Alex"), Participant.defaultB()))

        composeRule.onAllNodes(hasSetTextAction())[0].performTextReplacement("")

        assertEquals(null, conversation.participantA.name)
    }

    @Test
    fun choosingAColourSelectsItForThatPersonOnly() {
        show()

        swatches("Green")[0].performClick()

        assertEquals(ColourRole.Green, conversation.participantA.colour)
        assertEquals(ColourRole.Orange, conversation.participantB.colour)
        swatches("Green")[0].assertIsSelected()
        swatches("Green")[1].assertIsNotSelected()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun bothPeopleCanChooseTheSameColour() {
        show()

        swatches("Orange")[0].assertIsEnabled().performClick()

        assertEquals(ColourRole.Orange, conversation.participantA.colour)
        assertEquals(ColourRole.Orange, conversation.participantB.colour)
        swatches("Orange")[0].assertIsSelected()
        swatches("Orange")[1].assertIsSelected()
        ColourRole.entries.forEach { role ->
            swatches(
                role.name,
            ).fetchSemanticsNodes().forEach { assertEquals(null, it.config.getOrNull(SemanticsProperties.StateDescription)) }
        }
    }

    @Test
    fun theChosenColourIsNamedInTextAsWellAsShown() {
        show(Conversation(Participant(ParticipantId.A, ColourRole.Red), Participant.defaultB()))

        composeRule.onNodeWithText("Colour: Red").assertExists()
        composeRule.onNodeWithText("Colour: Orange").assertExists()
    }

    @Test
    fun doneIsReported() {
        show()

        composeRule.onNodeWithText("Done").performClick()

        assertEquals(1, done)
    }

    @Test
    fun aLongNameIsCutToTheLimit() {
        show()

        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("x".repeat(PARTICIPANT_NAME_MAX_LENGTH + 10))

        assertEquals(PARTICIPANT_NAME_MAX_LENGTH, conversation.participantA.name?.length)
    }

    @Test
    fun opensVoiceTypingSettings() {
        show()

        composeRule.onNodeWithText("Voice typing settings").performScrollTo().performClick()

        assertEquals(1, markingOpened)
    }
}
