package com.oneloneraven.deaftly.ui.settings

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.marking.MarkingLevel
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
class MarkingSettingsScreenshotTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun capture(
        dark: Boolean,
        level: MarkingLevel = MarkingLevel.Default,
    ) {
        val viewModel = MarkingSettingsViewModel(FakeSettingsRepository(marking = level))
        composeRule.setContent { AppTheme(darkTheme = dark) { MarkingSettingsScreen(viewModel, onBack = {}) } }
        composeRule.waitForIdle()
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
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(dark = false)
}
