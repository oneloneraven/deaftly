package com.oneloneraven.deaftly.ui.onboarding

import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.PersonalNames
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
class SetupScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private val actions = SetupActions({}, {}, {}, {}, {}, {})

    private fun capture(
        step: SetupStep,
        dark: Boolean = false,
        chatName: String? = "Amara",
    ) {
        val state =
            SetupState.Ready(
                step = step,
                names = PersonalNames(firstName = "Amara", lastName = "Okafor", legalNameDiffers = step == SetupStep.AboutYou),
                profile = ChatProfile(chatName, ColourRole.Indigo, ColourRole.Orange),
                sidesSwapped = false,
            )
        composeRule.setContent { AppTheme(darkTheme = dark) { SetupContent(state, actions) } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun aboutYouLightTheme() = capture(SetupStep.AboutYou)

    @Test
    fun aboutYouDarkTheme() = capture(SetupStep.AboutYou, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun aboutYouLargeFontScale() = capture(SetupStep.AboutYou)

    @Test
    fun chatsLightTheme() = capture(SetupStep.Chats)

    @Test
    fun chatsDarkTheme() = capture(SetupStep.Chats, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun chatsLargeFontScale() = capture(SetupStep.Chats)

    @Test
    fun chatsWithNoNameYet() = capture(SetupStep.Chats, chatName = null)

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h640dp")
    fun chatsOnAShortPhone() = capture(SetupStep.Chats)
}
