package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

private const val LONG_PRESS_MILLIS = 1_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class ChatKeyboardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val edited = mutableListOf<Int>()
    private val turns = mutableListOf<ParticipantId>()
    private var dark by mutableStateOf(false)
    private lateinit var inputMode: InputModeManager

    private val conversation =
        Conversation(Participant.defaultA("Amara"), Participant.defaultB("Sam"))
            .appendVoiceTyped("Bouque", listOf(WordMark(0, 6, listOf("book"))))

    @Before
    fun setUp() = composeRule.enableAccessibilityChecks()

    private fun show() {
        composeRule.setContent {
            inputMode = LocalInputModeManager.current
            AppTheme(darkTheme = dark) {
                Column {
                    TurnControl(conversation, sidesSwapped = false, onSelect = { turns += it })
                    MessageList(
                        conversation,
                        ChatTextSize.Medium,
                        false,
                        MessageActions(
                            onQuote = {},
                            onDelete = {},
                            onEdit = { edited += it },
                        ),
                        Modifier.fillMaxWidth().height(400.dp),
                        editable = { true },
                    )
                }
            }
        }
        composeRule.runOnIdle { inputMode.requestInputMode(InputMode.Keyboard) }
    }

    private fun SemanticsNodeInteraction.focused(): SemanticsNodeInteraction =
        also {
            performSemanticsAction(SemanticsActions.RequestFocus)
            assertIsFocused()
        }

    private fun turnSwitch() = composeRule.onNodeWithContentDescription("Whose turn")

    private fun message() = composeRule.onNodeWithContentDescription("Sam: Bouque", substring = true)

    @Test
    fun enterOnTheTurnSwitchChangesWhoseTurnItIs() {
        show()

        turnSwitch().focused().performKeyInput { pressKey(Key.Enter) }

        assertEquals(listOf(if (conversation.turn == ParticipantId.A) ParticipantId.B else ParticipantId.A), turns)
    }

    @Test
    fun enterOnAMessageEditsIt() {
        show()

        message().focused().performKeyInput { pressKey(Key.Enter) }

        assertEquals(listOf(conversation.messages.single().id), edited)
    }

    @Test
    fun holdingEnterOnAMessageOpensTheMenuThatReachesItsMarkedWords() {
        show()

        message().focused().performKeyInput { pressKey(Key.Enter, LONG_PRESS_MILLIS) }
        composeRule.onNodeWithText("Check “Bouque”").assertIsDisplayed()

        assertEquals(emptyList(), edited)
    }

    @Test
    fun focusIsVisibleInBothThemes() {
        show()
        listOf(false, true).forEach { theme ->
            dark = theme
            composeRule.waitForIdle()
            listOf(turnSwitch(), message()).forEach { control ->
                val before =
                    control
                        .captureToImage()
                        .toPixelMap()
                        .buffer
                        .copyOf()
                control.focused()
                val after = control.captureToImage().toPixelMap().buffer
                assertNotEquals(before.toList(), after.toList())
            }
            composeRule.onNodeWithText("Amara").performSemanticsAction(SemanticsActions.RequestFocus)
        }
    }
}
