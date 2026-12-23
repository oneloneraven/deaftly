package com.oneloneraven.deaftly.ui.settings

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class VoiceTypingSettingsScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun capture(
        dark: Boolean,
        level: MarkingLevel = MarkingLevel.Default,
        keepScreenOn: Boolean = true,
        scrollTo: String? = null,
    ) {
        val viewModel = VoiceTypingSettingsViewModel(FakeSettingsRepository(marking = level, keepScreenOn = keepScreenOn))
        composeRule.setContent { AppTheme(darkTheme = dark) { VoiceTypingSettingsScreen(viewModel, onBack = {}) } }
        composeRule.waitForIdle()
        scrollTo?.let { composeRule.onNodeWithText(it).performScrollTo() }
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun lightTheme() = capture(dark = false)

    @Test
    fun darkTheme() = capture(dark = true)

    @Test
    fun level0() = capture(dark = false, level = MarkingLevel.Off)

    @Test
    fun level1() = capture(dark = false, level = MarkingLevel.UnknownWords)

    @Test
    fun level3() = capture(dark = false, level = MarkingLevel.Medium)

    @Test
    fun screenOnOff() = capture(dark = true, keepScreenOn = false)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(dark = false)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScaleWhileListening() =
        capture(dark = false, scrollTo = "Stops the screen dimming or locking while voice typing is listening.")
}
