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
class TourScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun capture(
        card: TourCard,
        dark: Boolean = false,
    ) {
        composeRule.setContent { AppTheme(darkTheme = dark) { TourScreen(fromHelp = false, onLeave = {}, initialCard = card) } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun startTypingLightTheme() = capture(TourCard.StartTyping)

    @Test
    fun templatesLightTheme() = capture(TourCard.Templates)

    @Test
    fun faceToFaceLightTheme() = capture(TourCard.FaceToFace)

    @Test
    fun sideBySideLightTheme() = capture(TourCard.SideBySide)

    @Test
    fun transcribeLightTheme() = capture(TourCard.Transcribe)

    @Test
    fun startTypingDarkTheme() = capture(TourCard.StartTyping, dark = true)

    @Test
    fun templatesDarkTheme() = capture(TourCard.Templates, dark = true)

    @Test
    fun faceToFaceDarkTheme() = capture(TourCard.FaceToFace, dark = true)

    @Test
    fun sideBySideDarkTheme() = capture(TourCard.SideBySide, dark = true)

    @Test
    fun transcribeDarkTheme() = capture(TourCard.Transcribe, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun startTypingLargeFontScale() = capture(TourCard.StartTyping)

    @Test
    @Config(fontScale = 2f)
    fun sideBySideLargeFontScale() = capture(TourCard.SideBySide)

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h640dp")
    fun sideBySideOnAShortPhone() = capture(TourCard.SideBySide)

    @Test
    @Config(qualifiers = "en-rGB-w780dp-h360dp-land")
    fun startTypingOnALandscapePhone() = capture(TourCard.StartTyping)

    @Test
    @Config(qualifiers = "en-rGB-w780dp-h360dp-land")
    fun sideBySideOnALandscapePhone() = capture(TourCard.SideBySide)

    @Test
    @Config(qualifiers = "en-rGB-w780dp-h360dp-land", fontScale = 2f)
    fun sideBySideOnALandscapePhoneLargeFontScale() = capture(TourCard.SideBySide)

    @Test
    @Config(qualifiers = "en-rGB-w1280dp-h800dp-land")
    fun templatesOnALandscapeTablet() = capture(TourCard.Templates, dark = true)
}
