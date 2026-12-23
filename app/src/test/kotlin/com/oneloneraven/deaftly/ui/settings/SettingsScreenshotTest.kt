package com.oneloneraven.deaftly.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.home.FakeTemplateRepository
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
class SettingsScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun capture(
        dark: Boolean,
        highContrast: Boolean = false,
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = dark, highContrast = highContrast) {
                SettingsScreen(version = "1.23.12", onClose = {}, onOpen = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    private fun capturePage(
        section: SettingsSection,
        dark: Boolean = false,
    ) {
        val settings = FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green), ShowScheme.YellowOnBlack)
        val templates = FakeTemplateRepository(emptyList(), listOf(Template("a", "A", "Everyday", "Hello", builtIn = true)))
        val viewModel = SettingsViewModel(settings, templates)
        composeRule.setContent { AppTheme(darkTheme = dark) { SettingsPageScreen(section, viewModel, onBack = {}) } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun templatesPageLightTheme() = capturePage(SettingsSection.Templates)

    @Test
    fun chatPageLightTheme() = capturePage(SettingsSection.Chat)

    @Test
    fun chatPageDarkTheme() = capturePage(SettingsSection.Chat, dark = true)

    @Test
    @Config(fontScale = 2f)
    fun chatPageLargeFontScale() = capturePage(SettingsSection.Chat)

    @Test
    fun showPageLightTheme() = capturePage(SettingsSection.Show)

    @Test
    fun showPageDarkTheme() = capturePage(SettingsSection.Show, dark = true)

    @Test
    fun appearancePageLightTheme() = capturePage(SettingsSection.Appearance)

    @Test
    fun lightTheme() = capture(dark = false)

    @Test
    fun darkTheme() = capture(dark = true)

    @Test
    fun highContrastLightTheme() = capture(dark = false, highContrast = true)

    @Test
    fun highContrastDarkTheme() = capture(dark = true, highContrast = true)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(dark = false)

    private fun capturePickers() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Surface {
                    Column(
                        modifier = Modifier.padding(Deaftly.spacing.space20),
                        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space24),
                    ) {
                        ThemePicker(selected = ThemeMode.System, highContrast = false, onSelect = {})
                        ShowSchemePicker(selected = ShowScheme.YellowOnBlack, onSelect = {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    @Config(fontScale = 2f)
    fun pickersLargeFontScale() = capturePickers()

    @Test
    @Config(qualifiers = "en-rGB-w280dp-h844dp", fontScale = 2f)
    fun pickersStackedOnANarrowScreen() = capturePickers()
}
