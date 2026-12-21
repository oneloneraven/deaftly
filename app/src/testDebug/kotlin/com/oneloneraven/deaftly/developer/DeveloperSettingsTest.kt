package com.oneloneraven.deaftly.developer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.speech.SpeechTuning
import com.oneloneraven.deaftly.speech.speechTuning
import com.oneloneraven.deaftly.ui.settings.SettingsScreen
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
class DeveloperSettingsTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val settings = DeveloperSettings(context).also { it.reset() }

    @Test
    fun startsAtTheShippedDefaults() {
        assertEquals(SpeechTuning(), settings.tuning())
    }

    @Test
    fun savedValuesReachTheSpeechEngineAndResetRestoresTheDefaults() {
        settings.save(SpeechTuning(pauseSeconds = 1.25f, primingSeconds = 0f))

        assertEquals(SpeechTuning(1.25f, 0f), speechTuning(context))
        assertEquals(SpeechTuning(1.25f, 0f), DeveloperSettings.inUse)

        settings.reset()

        assertEquals(SpeechTuning(), speechTuning(context))
    }

    @Test
    fun showsEachValueAndResets() {
        var reset = false
        composeRule.setContent {
            AppTheme(highContrast = false) {
                DeveloperSettingsContent(SpeechTuning(pauseSeconds = 1.5f), onChange = {}, onReset = { reset = true })
            }
        }

        composeRule.onNodeWithText("Pause that ends a message: 1.50 s").assertIsDisplayed()
        composeRule.onNodeWithText("Silence before listening: 0.50 s").assertIsDisplayed()
        composeRule.onNodeWithText("Reset to the shipped defaults").performClick()

        assertEquals(true, reset)
    }

    @Test
    fun theSettingsHubOpensDeveloperSettings() {
        var opened = false
        composeRule.setContent {
            AppTheme(highContrast = false) {
                SettingsScreen(
                    version = "1.23.12",
                    onClose = {},
                    onOpen = {},
                    developer = developerSettingsPage,
                    onOpenDeveloper = { opened = true },
                )
            }
        }

        composeRule.onNodeWithText("Developer settings").performScrollTo().performClick()

        assertEquals(true, opened)
    }

    @Test
    fun theDeveloperPageShowsTheStoredSettings() {
        settings.save(SpeechTuning(pauseSeconds = 2f, primingSeconds = 1f))
        composeRule.setContent { AppTheme(highContrast = false) { developerSettingsPage?.Screen(onBack = {}) } }

        composeRule.onNodeWithText("Developer settings").assertIsDisplayed()
        composeRule.onNodeWithText("Pause that ends a message: 2.00 s").assertIsDisplayed()
        composeRule.onNodeWithText("Silence before listening: 1.00 s").assertIsDisplayed()
    }
}
