package com.oneloneraven.deaftly.ui.facetoface

import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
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
class FaceToFaceScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private val sent =
        listOf(
            "Hello. I’m deaf, so I’m typing to you.",
            "Could I have a table for two, please?",
            "By the window if you can.",
        ).map { FormattedText(it) }

    private fun capture(
        dark: Boolean,
        messages: List<FormattedText> = sent,
        typing: String = "And could we see the menu",
        styles: List<StyleRange> = emptyList(),
        own: Participant = Participant(ParticipantId.A, ColourRole.Indigo, "Sam"),
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                FaceToFaceContent(messages, Composition(FormattedText(typing, styles)), own, FaceToFaceActions({}, {}, {}, {}, {}))
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun lightTheme() = capture(dark = false)

    @Test
    fun darkTheme() = capture(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(dark = false)

    @Test
    fun emptyLightTheme() = capture(dark = false, messages = emptyList(), typing = "")

    private val formatted =
        listOf(
            FormattedText("Hello. I’m deaf, so I’m typing to you.", listOf(StyleRange(7, 15, SpanStyle.Bold))),
            FormattedText("Could I have a table for two, please?", listOf(StyleRange(15, 28, SpanStyle.Highlight))),
        )

    @Test
    fun formattedLightTheme() =
        capture(
            dark = false,
            messages = formatted,
            styles = listOf(StyleRange(21, 25, SpanStyle.Italic)),
            own = Participant(ParticipantId.A, ColourRole.Green, "Sam"),
        )

    @Test
    fun formattedDarkTheme() =
        capture(
            dark = true,
            messages = formatted,
            styles = listOf(StyleRange(21, 25, SpanStyle.Italic)),
            own = Participant(ParticipantId.A, ColourRole.Blue, "Sam"),
        )

    private val fourLines =
        "Could we have a table for two by the window, please? We are celebrating a birthday and would love " +
            "somewhere quiet, with a high chair if you have one, and the vegetarian menu as well."

    @Test
    fun fieldEmptyLightTheme() = capture(dark = false, typing = "")

    @Test
    fun fieldEmptyDarkTheme() = capture(dark = true, typing = "")

    @Test
    @Config(fontScale = 2f)
    fun fieldEmptyLargeFontScale() = capture(dark = false, typing = "")

    @Test
    fun fieldOneLineLightTheme() = capture(dark = false, typing = "Table for two")

    @Test
    fun fieldOneLineDarkTheme() = capture(dark = true, typing = "Table for two")

    @Test
    @Config(fontScale = 2f)
    fun fieldOneLineLargeFontScale() = capture(dark = false, typing = "Table for two")

    @Test
    fun fieldFourLinesLightTheme() = capture(dark = false, typing = fourLines)

    @Test
    fun fieldFourLinesDarkTheme() = capture(dark = true, typing = fourLines)

    @Test
    @Config(fontScale = 2f)
    fun fieldFourLinesLargeFontScale() = capture(dark = false, typing = fourLines)
}
