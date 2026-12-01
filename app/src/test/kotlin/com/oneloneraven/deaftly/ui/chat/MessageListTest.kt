package com.oneloneraven.deaftly.ui.chat

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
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
        liveText: String = "",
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
                    liveText = liveText,
                    editable = { true },
                )
            }
        }
        composeRule.waitForIdle()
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
        val x = if (onRight) pixels.width - 1 - INSIDE_RIM else INSIDE_RIM
        return pixels[x, bounds.center.y.toInt()]
    }

    private val waiter = ColourRole.Gold.colours(dark = false).strong
    private val sam = ColourRole.Blue.colours(dark = false).strong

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
    fun liveVoiceTypingShowsTheNameWhenTheSpeakerChanges() {
        show(scriptConversation(), liveText = "Of course")

        tags("Waiter").assertCountEquals(3)
    }

    @Test
    fun liveVoiceTypingContinuesTheHearingPersonsRunWithoutTheirName() {
        show(scriptConversation(turn = ParticipantId.B).append(RichText.spans("Anything else?")), liveText = "Of course")

        tags("Waiter").assertCountEquals(3)
        composeRule.onNodeWithContentDescription("Waiter: Of course").assertIsDisplayed()
    }

    private companion object {
        const val GAP_PROBE = 10f
        const val INSIDE_RIM = 4
    }
}
