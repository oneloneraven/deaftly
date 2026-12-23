package com.oneloneraven.deaftly.ui.hub

import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class HubScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun capture(
        dark: Boolean,
        highContrast: Boolean = false,
    ) {
        composeRule.setContent { AppTheme(darkTheme = dark, highContrast = highContrast) { HubScreen(onNavigate = {}) } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    private fun captureDialog(
        dark: Boolean,
        option: String = "Face to face",
        canPin: Boolean = false,
    ) {
        composeRule.setContent { AppTheme(darkTheme = dark) { HubScreen(onNavigate = {}, addToHomeScreen = if (canPin) ({}) else null) } }
        composeRule.onNodeWithContentDescription("About $option").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(isDialog()).captureRoboImage()
    }

    private fun captureFooter(dark: Boolean) {
        composeRule.setContent { AppTheme(darkTheme = dark) { HubScreen(onNavigate = {}) } }
        composeRule.onNodeWithText("patreon.com/oneloneraven").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun highContrastLightTheme() = capture(dark = false, highContrast = true)

    @Test
    fun highContrastDarkTheme() = capture(dark = true, highContrast = true)

    @Test
    fun footerLightTheme() = captureFooter(dark = false)

    @Test
    fun footerDarkTheme() = captureFooter(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun footerLargeFontScale() = captureFooter(dark = false)

    @Test
    fun dialogLightTheme() = captureDialog(dark = false)

    @Test
    fun dialogDarkTheme() = captureDialog(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun dialogLargeFontScale() = captureDialog(dark = false)

    @Test
    fun dialogAddToHomeScreenLightTheme() = captureDialog(dark = false, canPin = true)

    @Test
    fun dialogAddToHomeScreenDarkTheme() = captureDialog(dark = true, option = "Transcribe", canPin = true)

    @Test
    @Config(fontScale = 2f)
    fun dialogAddToHomeScreenLargeFontScale() = captureDialog(dark = false, canPin = true)

    @Test
    fun dialogHelpLightTheme() = captureDialog(dark = false, option = "Help")

    @Test
    @Config(fontScale = 2f)
    fun dialogLongestCopyLargeFontScale() = captureDialog(dark = false, option = "Templates")

    @Test
    fun dialogShareLightTheme() = captureDialog(dark = false, option = "Share")

    @Test
    fun lightTheme() = capture(dark = false)

    @Test
    fun darkTheme() = capture(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(dark = false)
}
