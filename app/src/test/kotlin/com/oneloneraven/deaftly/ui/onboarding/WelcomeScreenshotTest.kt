package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.ui.test.onRoot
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
class WelcomeScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun capture(dark: Boolean = false) {
        composeRule.setContent { AppTheme(darkTheme = dark) { WelcomeScreen(onGetStarted = {}, onSkip = {}) } }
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

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h640dp")
    fun shortPhone() = capture()

    @Test
    @Config(qualifiers = "en-rGB-w800dp-h1280dp")
    fun tablet() = capture()

    @Test
    @Config(qualifiers = "en-rGB-w780dp-h360dp-land")
    fun landscapePhone() = capture()

    @Test
    @Config(qualifiers = "en-rGB-w1280dp-h800dp-land")
    fun landscapeTablet() = capture()

    @Test
    @Config(qualifiers = "en-rGB-w780dp-h360dp-land", fontScale = 2f)
    fun landscapePhoneLargeFontScale() = capture()
}
