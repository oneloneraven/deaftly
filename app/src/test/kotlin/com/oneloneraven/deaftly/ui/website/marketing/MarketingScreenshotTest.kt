package com.oneloneraven.deaftly.ui.website.marketing

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.ShowTextSize
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.core.template.Placeholder
import com.oneloneraven.deaftly.core.template.PlaceholderType
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.help.HelpRepository
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.templates.BuiltInIds
import com.oneloneraven.deaftly.ui.chat.ChatViewModel
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.chat.HangingAudio
import com.oneloneraven.deaftly.ui.fill.FillScreen
import com.oneloneraven.deaftly.ui.fill.FillViewModel
import com.oneloneraven.deaftly.ui.help.HelpTopicsScreen
import com.oneloneraven.deaftly.ui.home.FakeTemplateRepository
import com.oneloneraven.deaftly.ui.hub.HubScreen
import com.oneloneraven.deaftly.ui.settings.SettingsPageScreen
import com.oneloneraven.deaftly.ui.settings.SettingsSection
import com.oneloneraven.deaftly.ui.settings.SettingsViewModel
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.website.EXAMPLE_NAMES
import com.oneloneraven.deaftly.ui.website.WebsiteScreenshotTest
import org.junit.Test
import org.robolectric.annotation.Config

private const val LOAD_TIMEOUT_MILLIS = 10_000L

private val PRESCRIPTION =
    Template(
        id = "prescription",
        title = "Prescription",
        category = "Health",
        body = "Hi! I’m deaf. I’m collecting a prescription for {name}. It’s for {medicine}.",
        placeholders =
            listOf(
                Placeholder("name", "Your name", PlaceholderType.Typing, fillsWith = PersonalField.LegalName),
                Placeholder(
                    "medicine",
                    "Which medicine?",
                    PlaceholderType.Choices,
                    listOf("Hydroxychloroquine", "Levothyroxine", "Amitriptyline", "Esomeprazole"),
                ),
            ).associateBy { it.key },
    )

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
        fillThenShow(BuiltInIds.ORDER_FOOD, orderFood())
        fillInOrder()
        composeRule.onNodeWithText("Show").performClick()
        composeRule.waitForIdle()
        capture()
    }

    private fun fillThenShow(
        templateId: String,
        viewModel: FillViewModel,
        textSize: ShowTextSize = ShowTextSize.Large,
    ) {
        var shown by mutableStateOf<Route.Show?>(null)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                shown?.let { ShowMessage(it.text, it.highlights, textSize) }
                    ?: FillScreen(templateId, viewModel, onNavigate = { shown = it as Route.Show }, onBack = {})
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun ownTemplateEmpty() {
        openPrescription()
        capture()
    }

    @Test
    fun ownTemplateChoices() {
        openPrescription()
        composeRule.onNodeWithText("medicine").performClick()
        composeRule.waitForIdle()
        capture(wholeScreen = true)
    }

    @Test
    fun ownTemplateFilled() {
        openPrescription()
        pickMedicine()
        capture()
    }

    @Test
    fun ownTemplateShow() {
        openPrescription()
        pickMedicine()
        composeRule.onNodeWithText("Show").performClick()
        composeRule.waitForIdle()
        capture()
    }

    private fun openPrescription() {
        val templates = FakeTemplateRepository(listOf(PRESCRIPTION))
        val settings = FakeSettingsRepository(names = PersonalNames(firstName = "Tomasz", lastName = "Kowalczyk"))
        val viewModel = FillViewModel(PRESCRIPTION.id, templates, settings, SavedStateHandle())
        fillThenShow(PRESCRIPTION.id, viewModel, ShowTextSize.Default)
    }

    private fun pickMedicine() {
        composeRule.onNodeWithText("medicine").performClick()
        composeRule.onNodeWithText("Levothyroxine").performClick()
        composeRule.waitForIdle()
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

    @Test
    fun helpFeedback() {
        val repository = HelpRepository(ApplicationProvider.getApplicationContext<Context>().assets)
        composeRule.setContent { AppTheme(darkTheme = false) { HelpTopicsScreen(repository, onOpen = {}, onClose = {}) } }
        composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) { composeRule.onAllNodesWithText("Quick start").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("Tell us what you think").performScrollTo()
        composeRule.onRoot().performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Report an issue").assertIsDisplayed()
        composeRule.onNodeWithText("Tell us what you think").assertIsDisplayed()
        capture()
    }
}
