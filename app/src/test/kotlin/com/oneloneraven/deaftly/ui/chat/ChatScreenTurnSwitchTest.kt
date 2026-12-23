package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.conversation.MessageActions
import com.oneloneraven.deaftly.ui.conversation.MessageList
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class ChatScreenTurnSwitchTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private val lifecycle = TestLifecycle()
    private lateinit var focusManager: FocusManager

    private fun show(turn: ParticipantId) {
        val viewModel =
            ChatViewModel(
                FakeSettingsRepository(ChatProfile("Sam", ColourRole.Indigo)),
                SavedStateHandle(),
                stores = ChatStores(FakeSavedChatStore(), openChats(orderingConversation(turn)), testWriteScope),
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        composeRule.setContent {
            focusManager = LocalFocusManager.current
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
                AppTheme { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) }
            }
        }
        composeRule.waitForIdle()
    }

    private val hasEmptyText = SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString(""))

    private fun field(owner: String) = composeRule.onNodeWithContentDescription("$owner’s message")

    private fun switchTo(name: String) {
        composeRule.onNodeWithText(name).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun theFieldIsReadyToTypeAgainWhenTheAppComesBack() {
        show(ParticipantId.A)
        composeRule.runOnIdle {
            focusManager.clearFocus()
            lifecycle.registry.currentState = Lifecycle.State.STARTED
        }

        composeRule.runOnIdle { lifecycle.registry.currentState = Lifecycle.State.RESUMED }

        field("Sam").assertIsFocused()
    }

    @Test
    fun theFieldKeepsFocusWhenTheTurnPassesToTheHearingPerson() {
        show(ParticipantId.A)
        field("Sam").performClick()

        switchTo("Waiter")

        field("Waiter").assertIsFocused()
    }

    @Test
    fun theFieldKeepsFocusWhenTheTurnPassesBackToTheDeafUser() {
        show(ParticipantId.B)
        field("Waiter").performClick()

        switchTo("Sam")

        field("Sam").assertIsFocused()
    }

    @Test
    fun eachPersonKeepsTheirOwnDraftAcrossTurns() {
        show(ParticipantId.A)
        field("Sam").performTextInput("Thank you")

        switchTo("Waiter")
        field("Waiter").assert(hasEmptyText)
        field("Waiter").performTextInput("Enjoy")
        switchTo("Sam")

        field("Sam").assertTextEquals("Thank you")
        field("Sam").assertIsFocused()
    }

    private var listHeight by mutableStateOf(1200.dp)

    private fun showList(conversation: Conversation = scriptConversation()) {
        composeRule.setContent {
            AppTheme {
                Column {
                    MessageList(
                        conversation,
                        ChatTextSize.Large,
                        sidesSwapped = false,
                        MessageActions(onQuote = {}, onDelete = {}, onEdit = {}, onNotYours = {}),
                        Modifier.fillMaxWidth().height(listHeight).testTag(LIST),
                    )
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun shrinkList() {
        listHeight = 200.dp
        composeRule.waitForIdle()
    }

    @Test
    fun theLastMessageStaysInViewWhenTheListShrinks() {
        showList()

        shrinkList()

        composeRule.onNodeWithContentDescription("Sam: Mild please. And no nuts, I'm allergic.", substring = true).assertIsDisplayed()
    }

    @Test
    fun theListStaysWhereItIsWhenShrunkWhileReadingBack() {
        listHeight = 400.dp
        showList()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)

        shrinkList()

        composeRule.onNodeWithContentDescription("Waiter: Good evening. Are you ready to order?").assertIsDisplayed()
    }

    @Test
    fun theEndOfALongLastMessageStaysInViewWhenTheListShrinks() {
        val ending = "and that is the end of it."
        showList(scriptConversation().append(RichText.spans("A long reply. ".repeat(30) + ending)))

        shrinkList()

        val listBottom =
            composeRule
                .onNodeWithTag(LIST)
                .getUnclippedBoundsInRoot()
                .bottom
        val messageBottom =
            composeRule
                .onNodeWithContentDescription(ending, substring = true)
                .getUnclippedBoundsInRoot()
                .bottom
        assertTrue(messageBottom <= listBottom)
    }

    private companion object {
        const val LIST = "list"
    }
}

private class TestLifecycle : LifecycleOwner {
    val registry = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
    override val lifecycle: Lifecycle get() = registry
}
