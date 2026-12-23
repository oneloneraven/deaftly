package com.oneloneraven.deaftly.ui.transcribe

import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.chat.testWriteScope
import com.oneloneraven.deaftly.ui.conversation.ChatSave
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.TranscriberState
import com.oneloneraven.deaftly.ui.conversation.VoicePermissionPrompt
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.transcribe"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class TranscribeScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    @get:Rule
    val testName = TestName()

    private val heard =
        listOf(
            Heard("Hi, welcome in. Is it just the two of you tonight?"),
            Heard("Lovely. We have a table by the window if you'd like it."),
        )

    private val listening = TranscriberState(on = true, listening = true, hearing = true, live = "Can I get you any drinks while")

    private fun capture(
        dark: Boolean = false,
        state: TranscribeUiState = TranscribeUiState(heard, listening),
        prompt: VoicePermissionPrompt? = null,
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                TranscribeContent(
                    state,
                    prompt,
                    TranscribeActions({}, {}, {}, {}, { state.heard.isEmpty() }),
                    ChatSave(testWriteScope) { false },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun lightTheme() = capture()

    @Test
    fun darkTheme() = capture(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture()

    private fun captureEnding(dark: Boolean = false) {
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                TranscribeContent(
                    TranscribeUiState(heard, listening),
                    null,
                    TranscribeActions({}, {}, {}, {}, { false }),
                    ChatSave(testWriteScope) { false },
                )
            }
        }
        composeRule.onNodeWithContentDescription("End listening").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @Test
    fun endingLightTheme() = captureEnding()

    @Test
    fun endingDarkTheme() = captureEnding(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun endingLargeFontScale() = captureEnding()

    @Test
    fun bannerFacingYouLightTheme() = capture(state = TranscribeUiState(heard, listening, bannerFacesThem = false))

    @Test
    fun bannerHiddenDarkTheme() = capture(dark = true, state = TranscribeUiState(heard, listening, bannerHidden = true))

    @Test
    fun largeTextLightTheme() = capture(state = TranscribeUiState(heard, listening, ChatTextSize.Large))

    @Test
    fun extraLargeTextLightTheme() = capture(state = TranscribeUiState(heard, listening, ChatTextSize.ExtraLarge))

    @Test
    fun smallTextLightTheme() = capture(state = TranscribeUiState(heard, listening, ChatTextSize.Small))

    @Test
    fun waitingLightTheme() = capture(state = TranscribeUiState(voice = TranscriberState(on = true, listening = true, hearing = true)))

    @Test
    fun startingLightTheme() = capture(state = TranscribeUiState(voice = TranscriberState(on = true, listening = true)))

    @Test
    fun pausedDarkTheme() = capture(dark = true, state = TranscribeUiState(heard, TranscriberState(on = false)))

    private val marked =
        listOf(
            Heard("Hi, welcome in. Is it just the two of you tonight?", listOf(WordMark(31, 34, listOf("too"), corrected = true))),
            Heard("Lovely. We have a table by the widow if you'd like it.", listOf(WordMark(31, 36, listOf("window", "willow")))),
        )

    @Test
    fun marksLightTheme() = capture(state = TranscribeUiState(marked, listening))

    @Test
    fun marksDarkTheme() = capture(dark = true, state = TranscribeUiState(marked, listening))

    @Test
    fun unavailableLightTheme() = capture(state = TranscribeUiState(voice = TranscriberState(unavailable = true)))

    @Test
    fun permissionLightTheme() = capture(state = TranscribeUiState(), prompt = VoicePermissionPrompt(blocked = false, {}, {}))

    @Test
    fun permissionBlockedDarkTheme() =
        capture(dark = true, state = TranscribeUiState(), prompt = VoicePermissionPrompt(blocked = true, {}, {}))
}
