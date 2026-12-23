package com.oneloneraven.deaftly.ui.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.theme.colours
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1600dp")
class MessageListTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun show(
        conversation: Conversation,
        sidesSwapped: Boolean = false,
        editingId: Int? = null,
        onEdit: (Int) -> Unit = {},
    ) {
        composeRule.setContent {
            AppTheme {
                MessageList(
                    conversation,
                    ChatTextSize.Medium,
                    sidesSwapped,
                    MessageActions(onQuote = {}, onDelete = {}, onEdit = onEdit, onNotYours = {}),
                    Modifier.fillMaxSize(),
                    editable = { true },
                    editingId = editingId,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    @Config(qualifiers = "en-rGB-w390dp-h500dp")
    fun deletingAnOlderMessageKeepsTheReadersPlaceAndANewOneScrollsToTheEnd() {
        val long = (1..40).fold(scriptConversation()) { chat, number -> chat.append(RichText.spans("Line $number")) }
        var conversation by mutableStateOf(long)
        composeRule.setContent {
            AppTheme {
                MessageList(
                    conversation,
                    ChatTextSize.Medium,
                    false,
                    MessageActions(onQuote = {}, onDelete = {}, onEdit = {}),
                    Modifier.fillMaxSize(),
                )
            }
        }
        val line = { number: Int -> composeRule.onNodeWithContentDescription("Sam: Line $number") }
        line(40).assertIsDisplayed()
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        line(9).assertIsDisplayed()

        conversation = conversation.deleteMessage(conversation.messages.single { it.plainText == "Line 8" }.id)
        line(9).assertIsDisplayed()
        line(40).assertDoesNotExist()

        conversation = conversation.append(RichText.spans("Line 41"))
        line(41).assertIsDisplayed()
    }

    private fun tags(name: String) = composeRule.onAllNodesWithText(name.uppercase(), useUnmergedTree = true)

    @Test
    fun eachChangeOfSpeakerShowsTheirName() {
        show(scriptConversation())

        tags("Waiter").assertCountEquals(2)
        tags("Sam").assertCountEquals(2)
    }

    @Test
    fun aRunOfMessagesFromOnePersonShowsTheirNameOnce() {
        show(scriptConversation().append(RichText.spans("Thank you!")))

        tags("Sam").assertCountEquals(2)
        composeRule.onNodeWithContentDescription("Sam: Thank you!").assertIsDisplayed()
    }

    private fun colourAtEdge(
        name: String,
        onRight: Boolean,
    ): Color {
        val bounds = tags(name)[0].fetchSemanticsNode().boundsInRoot
        val pixels = composeRule.onRoot().captureToImage().toPixelMap()
        val x = if (onRight) pixels.width - 1 - EDGE_INSET else EDGE_INSET
        return pixels[x, bounds.center.y.toInt()]
    }

    private val waiter = ColourRole.Gold.colours(dark = false).fill
    private val sam = ColourRole.Blue.colours(dark = false).fill

    @Test
    fun theNameSitsFlushWithTheScreenEdgeOnEachSpeakersSide() {
        show(scriptConversation())

        assertEquals(waiter, colourAtEdge("Waiter", onRight = false))
        assertEquals(sam, colourAtEdge("Sam", onRight = true))
    }

    @Test
    fun swappedSidesMoveEachNameToTheOtherEdge() {
        show(scriptConversation(), sidesSwapped = true)

        assertEquals(waiter, colourAtEdge("Waiter", onRight = true))
        assertEquals(sam, colourAtEdge("Sam", onRight = false))
    }

    @Test
    fun theSpaceBetweenSpeakersIsNotPartOfTheNextMessage() {
        val edited = mutableListOf<Int>()
        show(scriptConversation(), onEdit = { edited += it })

        val tagTop = tags("Sam")[0].fetchSemanticsNode().boundsInRoot.top
        composeRule.onRoot().performTouchInput { click(Offset(centerX, tagTop - GAP_PROBE)) }
        composeRule.waitForIdle()

        assertEquals(emptyList(), edited)
    }

    @Test
    fun theMessageBeingEditedIsMarkedInTheScript() {
        val conversation = scriptConversation()
        show(conversation, editingId = conversation.messages[1].id)

        composeRule
            .onNodeWithContentDescription(
                "Sam: Yes please",
                substring = true,
            ).assert(hasContentDescription("being edited", substring = true))
        composeRule.onAllNodesWithText("EDITING", useUnmergedTree = true).assertCountEquals(1)
    }

    private companion object {
        const val GAP_PROBE = 10f
        const val EDGE_INSET = 4
    }
}
