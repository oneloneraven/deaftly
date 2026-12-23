package com.oneloneraven.deaftly.ui.settings

import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsPickersTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun showThemePicker() {
        composeRule.setContent { AppTheme { ThemePicker(selected = ThemeMode.System, highContrast = false, onSelect = {}) } }
    }

    private fun top(label: String) = composeRule.onNodeWithText(label).getBoundsInRoot().top

    @Test
    @Config(qualifiers = "en-rGB-w320dp-h800dp", fontScale = 1.15f)
    fun themeOptionsShareOneRowOnANarrowScreen() {
        showThemePicker()

        assertEquals(top("System"), top("Light"))
        assertEquals(top("Light"), top("Dark"))
    }

    @Test
    @Config(qualifiers = "en-rGB-w280dp-h800dp", fontScale = 2f)
    fun themeOptionsStackWhenALabelWouldNotFitInARow() {
        showThemePicker()

        assertTrue(top("Light") > top("System"))
        assertTrue(top("Dark") > top("Light"))
    }

    @Test
    @Config(qualifiers = "en-rGB-w360dp-h800dp")
    fun systemExplainsItFollowsTheDevice() {
        showThemePicker()

        composeRule.onNodeWithText("System").assertContentDescriptionContains("Matches your device", substring = true)
    }
}
