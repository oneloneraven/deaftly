package com.oneloneraven.deaftly.ui.settings

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class VoiceTypingSettingsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val settings = FakeSettingsRepository()
    private var backs = 0

    private val slider = hasContentDescription("Fuzzy marking")

    private fun levelIs(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)

    @Before
    fun setUp() {
        composeRule.enableAccessibilityChecks()
        val viewModel = VoiceTypingSettingsViewModel(settings)
        composeRule.setContent { AppTheme { VoiceTypingSettingsScreen(viewModel, onBack = { backs++ }) } }
        composeRule.waitForIdle()
    }

    @Test
    fun startsAtTheDefaultLevelAndExplainsIt() {
        composeRule.onNode(slider).assert(levelIs("Level 2, Very similar sounds"))
        composeRule.onNodeWithText("Also underlines real words that sound like", substring = true).assertExists()
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun movingTheSliderSavesTheLevelAndExplainsIt() {
        composeRule.onNode(slider).performSemanticsAction(SemanticsActions.SetProgress) { check(it(0f)) }
        composeRule.waitForIdle()

        assertEquals(MarkingLevel.Off, runBlocking { settings.voiceTyping.first().markingLevel })
        composeRule.onNode(slider).assert(levelIs("Level 0, Off"))
        composeRule.onNodeWithText("No words are underlined,", substring = true).assertExists()

        composeRule.onNode(slider).performSemanticsAction(SemanticsActions.SetProgress) { check(it(3f)) }
        composeRule.waitForIdle()

        assertEquals(MarkingLevel.Medium, runBlocking { settings.voiceTyping.first().markingLevel })
        composeRule.onNodeWithText("3 · Similar sounds too").assertExists()
        composeRule.onNodeWithText("Also underlines words Deaftly was less sure about", substring = true).assertExists()
    }

    @Test
    fun hasTheTwoNamedSections() {
        composeRule.onNodeWithText("Voice typing").assertExists()
        composeRule.onNode(hasText("TRANSCRIPTION MARKING") and isHeading()).assertExists()
        composeRule.onNode(hasText("WHILE LISTENING") and isHeading()).performScrollTo().assertExists()
    }

    @Test
    fun keepsTheScreenOnByDefaultAndCanBeTurnedOff() {
        val tickBox = composeRule.onNode(hasText("Keep the screen on") and isToggleable())
        tickBox.performScrollTo().assertIsOn()

        tickBox.performClick()
        composeRule.waitForIdle()

        tickBox.assertIsOff()
        assertFalse(runBlocking { settings.voiceTyping.first().keepScreenOn })
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun hidesFillerWordsByDefaultAndCanBeTurnedOff() {
        val tickBox = composeRule.onNode(hasText("Hide filler words") and isToggleable())
        tickBox.performScrollTo().assertIsOn()

        tickBox.performClick()
        composeRule.waitForIdle()

        tickBox.assertIsOff()
        assertFalse(runBlocking { settings.voiceTyping.first().hideFillerWords })
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }
}
