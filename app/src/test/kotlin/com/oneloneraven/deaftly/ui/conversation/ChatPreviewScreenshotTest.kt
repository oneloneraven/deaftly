package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.theme.Deaftly
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class ChatPreviewScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun capture(
        profile: ChatProfile,
        dark: Boolean = false,
        sidesSwapped: Boolean = false,
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                Surface { ChatPreview(profile, sidesSwapped, Modifier.padding(Deaftly.spacing.space20)) }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    private val jamal = ChatProfile("Jamal", ColourRole.Green, ColourRole.Blue)

    @Test
    fun lightTheme() = capture(jamal)

    @Test
    fun darkTheme() = capture(jamal, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(jamal)

    @Test
    fun noNameShowsMeInTheDefaultColours() = capture(ChatProfile())

    @Test
    fun swappedSidesPutYoursOnTheLeft() = capture(jamal, sidesSwapped = true)
}
