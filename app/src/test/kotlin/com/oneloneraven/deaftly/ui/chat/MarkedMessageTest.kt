package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.conversation.MessageActions
import com.oneloneraven.deaftly.ui.conversation.MessageList
import com.oneloneraven.deaftly.ui.conversation.label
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
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class MarkedMessageTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private val edits = mutableListOf<Int>()
    private val corrections = mutableListOf<Triple<Int, Int, String>>()
    private val kept = mutableListOf<Pair<Int, Int>>()

    private fun show(conversation: Conversation) {
        composeRule.setContent {
            AppTheme {
                MessageList(
                    conversation,
                    ChatTextSize.Medium,
                    false,
                    MessageActions(
                        onQuote = {},
                        onDelete = {},
                        onEdit = { edits += it },
                        onCorrectWord = { id, start, word -> corrections += Triple(id, start, word) },
                        onKeepWord = { id, start -> kept += id to start },
                    ),
                    Modifier.fillMaxSize(),
                    editable = { true },
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun tapStartOf(text: String) {
        composeRule.onNodeWithText(text, useUnmergedTree = true).performTouchInput { click(Offset(WORD_START, centerY)) }
        composeRule.waitForIdle()
    }

    private val bouque =
        Conversation(Participant.defaultA(), Participant.defaultB("Sam"))
            .appendTranscribed("Bouque", listOf(WordMark(0, 6, listOf("book", "back", "bug"))))

    @Test
    fun tappingAMarkedWordOffersAlternativesInsteadOfEditing() {
        show(bouque)

        tapStartOf("Bouque")
        composeRule.onNodeWithText("Might be").assertExists()
        composeRule.onNodeWithText("Back").performClick()

        assertEquals(listOf(Triple(0, 0, "back")), corrections)
        assertTrue(edits.isEmpty())
    }

    @Test
    fun aTapBesideAShortMarkedWordStillOpensIt() {
        show(
            Conversation(Participant.defaultA(), Participant.defaultB("Sam"))
                .appendTranscribed("I can book a table", listOf(WordMark(11, 12, listOf("at")))),
        )
        val node = composeRule.onNodeWithText("I can book a table", useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        check(
            node
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action
                ?.invoke(layouts) == true,
        )
        val word = layouts.single().getBoundingBox(11)

        node.performTouchInput { click(Offset(word.right + word.width, word.center.y)) }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Might be").assertExists()
        assertTrue(edits.isEmpty())
    }

    @Test
    fun keepClearsTheMark() {
        show(bouque)

        tapStartOf("Bouque")
        composeRule.onNodeWithText("Keep “Bouque”").performClick()

        assertEquals(listOf(0 to 0), kept)
    }

    @Test
    fun screenReadersHearTheWordsToCheckAndCanOpenThem() {
        show(bouque)

        val message = composeRule.onNodeWithContentDescription("Sam: Bouque. Words to check: Bouque")
        val check =
            message.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Check “Bouque”" }
        composeRule.runOnIdle { check.action() }
        composeRule.onNodeWithText("Might be").assertExists()
    }

    @Test
    fun aMessageWithoutMarksStillOpensForEditing() {
        show(Conversation(Participant.defaultA(), Participant.defaultB("Sam")).appendTranscribed("Book"))

        tapStartOf("Book")

        assertEquals(listOf(0), edits)
    }

    private companion object {
        const val WORD_START = 12f
    }
}
