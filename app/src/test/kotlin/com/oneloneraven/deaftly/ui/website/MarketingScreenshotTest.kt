package com.oneloneraven.deaftly.ui.website

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.templates.BuiltInIds
import com.oneloneraven.deaftly.ui.chat.ChatViewModel
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.chat.HangingAudio
import com.oneloneraven.deaftly.ui.fill.FillScreen
import com.oneloneraven.deaftly.ui.fill.FillViewModel
import com.oneloneraven.deaftly.ui.home.FakeTemplateRepository
import com.oneloneraven.deaftly.ui.hub.HubScreen
import com.oneloneraven.deaftly.ui.settings.SettingsPageScreen
import com.oneloneraven.deaftly.ui.settings.SettingsSection
import com.oneloneraven.deaftly.ui.settings.SettingsViewModel
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = "en-rGB-w390dp-h844dp-xhdpi")
class MarketingScreenshotTest : WebsiteScreenshotTest() {
    override fun captureName(method: String) = screenName(method)

    @Test
    fun fillWithName() {
        val viewModel =
            FillViewModel(
                BuiltInIds.CHECK_IN,
                FakeTemplateRepository(builtIns),
                FakeSettingsRepository(names = EXAMPLE_NAMES),
                SavedStateHandle(),
            )
        composeRule.setContent {
            AppTheme(darkTheme = false) { FillScreen(BuiltInIds.CHECK_IN, viewModel, onNavigate = {}, onBack = {}) }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("how to reply").performClick()
        composeRule.onNodeWithText("type here").performClick()
        composeRule.waitForIdle()
        capture()
    }

    @Test
    fun fillEmpty() {
        val viewModel = orderFood()
        shot { OrderFood(viewModel) }
    }

    @Test
    fun fillCameraOrType() {
        val viewModel = orderFood()
        composeRule.setContent { AppTheme(darkTheme = false) { OrderFood(viewModel) } }
        composeRule.onNodeWithText("menu item").performClick()
        composeRule.waitForIdle()
        capture(wholeScreen = true)
    }

    @Test
    fun showOrder() {
        val viewModel = orderFood()
        var shown by mutableStateOf<Route.Show?>(null)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                shown?.let { ShowMessage(it.text, it.highlights) } ?: OrderFood(viewModel, onNavigate = { shown = it as Route.Show })
            }
        }
        composeRule.waitForIdle()
        fillInOrder()
        composeRule.onNodeWithText("Show").performClick()
        composeRule.waitForIdle()
        capture()
    }

    @Test
    fun sideBySideMyTurn() {
        val viewModel = waiterChat(turn = ParticipantId.A)
        shot { SideBySide(viewModel) }
    }

    @Test
    fun sideBySideSwitched() = sideBySideAfterTapping("Switch sides", waiterChat(turn = ParticipantId.A))

    @Test
    fun sideBySideTranscribe() =
        sideBySideAfterTapping(
            "Start Transcribe",
            waiterChat(speech = listOf(SpeechEvent.Partial("Can I get you any drinks while")), audio = HangingAudio(1)),
        )

    private fun sideBySideAfterTapping(
        button: String,
        viewModel: ChatViewModel,
    ) {
        composeRule.setContent { AppTheme(darkTheme = false) { SideBySide(viewModel) } }
        composeRule.onNodeWithContentDescription(button).performClick()
        composeRule.waitForIdle()
        capture()
    }

    @Test
    fun transcribeTurned() = shot { Listening(bannerFacesThem = false) }

    @Test
    fun names() {
        val settings = FakeSettingsRepository(ChatProfile("Me", ColourRole.Blue), names = EXAMPLE_NAMES)
        val viewModel = SettingsViewModel(settings, FakeTemplateRepository(emptyList(), emptyList()))
        shot { SettingsPageScreen(SettingsSection.Templates, viewModel, onBack = {}) }
    }

    @Test
    fun addToHomeScreen() {
        composeRule.setContent { AppTheme(darkTheme = false) { HubScreen(onNavigate = {}, addToHomeScreen = {}) } }
        composeRule.onNodeWithContentDescription("About Transcribe").performScrollTo().performClick()
        composeRule.waitForIdle()
        capture()
    }
}
