package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.chat.correctWord
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.conversation.MessageActions
import com.oneloneraven.deaftly.ui.conversation.MessageList
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.chat"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class MarkedMessageScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    @get:Rule
    val testName = TestName()

    private val conversation =
        Conversation(Participant(ParticipantId.A, ColourRole.Green, "Amira"), Participant(ParticipantId.B, ColourRole.Blue, "Kwame"))
            .append(RichText.spans("Hi, can I book a table for Saturday?"))
            .appendTranscribed(
                "Bouque for how many? We have a nite table at seven",
                listOf(WordMark(0, 6, listOf("book", "back", "bug")), WordMark(31, 35, listOf("night", "nice"))),
            ).correctWord(1, 31, "night")

    @OptIn(ExperimentalRoborazziApi::class)
    private fun shot(
        dark: Boolean,
        textSize: ChatTextSize = ChatTextSize.Medium,
        openMenu: Boolean = false,
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                Surface {
                    MessageList(conversation, textSize, false, MessageActions({}, {}, {}), Modifier.fillMaxSize())
                }
            }
        }
        composeRule.waitForIdle()
        if (openMenu) {
            composeRule.onNodeWithText(conversation.messages[1].plainText, useUnmergedTree = true).performTouchInput {
                click(
                    Offset(
                        WORD_START,
                        top + WORD_START,
                    ),
                )
            }
            composeRule.waitForIdle()
        }
        captureScreenRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @Test
    fun marksLightTheme() = shot(dark = false)

    @Test
    fun marksDarkTheme() = shot(dark = true)

    @Test
    fun marksLargeText() = shot(dark = false, textSize = ChatTextSize.Large)

    @Test
    fun alternativesLightTheme() = shot(dark = false, openMenu = true)

    @Test
    fun alternativesDarkTheme() = shot(dark = true, openMenu = true)

    private companion object {
        const val WORD_START = 12f
    }
}
