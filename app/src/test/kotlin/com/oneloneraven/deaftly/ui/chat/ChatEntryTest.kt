package com.oneloneraven.deaftly.ui.chat

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.storage.ChatStores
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
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class ChatEntryTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun show(turn: ParticipantId) {
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(ChatProfile("Sam", ColourRole.Indigo)),
                SavedStateHandle(),
                stores = ChatStores(FakeSavedChatStore(), openChats(orderingConversation(turn)), testWriteScope),
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        composeRule.setContent { AppTheme { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) } }
        composeRule.waitForIdle()
    }

    private fun entryTag(name: String) =
        composeRule
            .onAllNodesWithText(name.uppercase(), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .maxBy { it.boundsInRoot.top }
            .boundsInRoot

    private fun field(owner: String) = composeRule.onNodeWithContentDescription("$owner’s message").getUnclippedBoundsInRoot()

    private val rootWidth get() =
        composeRule
            .onRoot()
            .fetchSemanticsNode()
            .boundsInRoot.width

    @Test
    fun theEntrySitsOnTheDeafUsersSideUnderTheirName() {
        show(ParticipantId.A)

        val tag = entryTag("Sam")
        assertTrue(tag.top > entryTag("Waiter").top)
        assertTrue(tag.center.x > rootWidth / 2)
        assertTrue(tag.bottom <= field("Sam").top.value * composeRule.density.density)
    }

    @Test
    fun theFieldIsFocusedReadyToTypeWhenTheChatOpens() {
        show(ParticipantId.A)

        composeRule.onNodeWithContentDescription("Sam\u2019s message").assertIsFocused()
    }

    @Test
    fun theEntryShowsTheNameEvenWhenTheSpeakerSentTheLastMessage() {
        show(ParticipantId.B)

        assertEquals(3, composeRule.onAllNodesWithText("WAITER", useUnmergedTree = true).fetchSemanticsNodes().size)
        assertTrue(entryTag("Waiter").center.x < rootWidth / 2)
    }

    @Test
    fun passingTheTurnMovesTheEntryToTheOtherSide() {
        show(ParticipantId.A)

        composeRule.onNodeWithText("Waiter").performClick()
        composeRule.waitForIdle()

        assertTrue(entryTag("Waiter").top > entryTag("Sam").top)
        assertTrue(entryTag("Waiter").center.x < rootWidth / 2)
    }

    @Test
    fun theToolbarButtonsAreFortyEightDpTargetsWithNoGapsBetweenThem() {
        show(ParticipantId.A)

        val buttons =
            listOf("Bold", "Italic", "Highlight", "Insert template").map {
                composeRule.onNodeWithContentDescription(it).getUnclippedBoundsInRoot()
            }
        buttons.forEach {
            assertEquals(48.dp, it.right - it.left)
            assertEquals(48.dp, it.bottom - it.top)
        }
        buttons.zipWithNext().forEach { (first, next) -> assertEquals(first.right, next.left) }
        val send = composeRule.onNodeWithContentDescription("Send").getUnclippedBoundsInRoot()
        assertEquals(48.dp, send.right - send.left)
    }
}
