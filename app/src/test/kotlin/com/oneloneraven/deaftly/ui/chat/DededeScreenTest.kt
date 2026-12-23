package com.oneloneraven.deaftly.ui.chat

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val BREACH = "DEDEDE CONTAINMENT BREACH"
private const val CRITICAL_MASS = "APPROACHING CRITICAL MASS"
private const val EXCEEDED = "CRITICAL MASS EXCEEDED"
private const val STEP_MILLIS = 100L
private const val SHOW_LIMIT_MILLIS = 60_000L
private const val SETTLE_MILLIS = 2_000L
private const val BUZZ_PULSES = 32

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class DededeScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val testName = TestName()

    private val haptics = mutableListOf<HapticFeedbackType>()
    private val recordingHaptics =
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                haptics += hapticFeedbackType
            }
        }
    private lateinit var viewModel: ChatViewModel

    private fun show() {
        viewModel =
            ChatViewModel(
                FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green)),
                SavedStateHandle(),
                stores = ChatStores(FakeSavedChatStore(), openChats(), testWriteScope),
                createSpeechRecogniser = ::silentRecogniser,
                audio = silentAudio(),
            )
        composeRule.setContent {
            CompositionLocalProvider(LocalHapticFeedback provides recordingHaptics) {
                AppTheme { ChatScreen(viewModel, onEnd = {}, onInsertTemplate = {}) }
            }
        }
        composeRule.waitForIdle()
    }

    private fun sendCheatCode() {
        show()
        composeRule.onNode(hasSetTextAction()).performTextInput("^^dedede^^")
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithContentDescription("Send").performClick()
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun showing(description: String) = composeRule.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()

    private fun runShow(onExceeded: () -> Unit = {}): List<String> {
        val seen = mutableListOf<String>()
        var waited = 0L
        while (waited < SHOW_LIMIT_MILLIS && !(seen.lastOrNull() == EXCEEDED && !showing(EXCEEDED))) {
            note(seen, onExceeded)
            composeRule.mainClock.advanceTimeBy(STEP_MILLIS)
            waited += STEP_MILLIS
        }
        return seen
    }

    private fun note(
        seen: MutableList<String>,
        onExceeded: () -> Unit,
    ) {
        val banner = listOf(BREACH, CRITICAL_MASS, EXCEEDED).lastOrNull(::showing)
        if (banner != null && seen.lastOrNull() != banner) {
            seen += banner
            if (banner == EXCEEDED) onExceeded()
        }
    }

    private fun shot() = composeRule.onRoot().captureRoboImage("$SCREENSHOT_DIR/${this::class.qualifiedName}.${testName.methodName}.png")

    @Test
    fun theCheatCodeStartsTheShowInsteadOfSendingAMessage() {
        sendCheatCode()

        assertTrue(showing(BREACH))
        composeRule.onNodeWithText("No messages yet").assertExists()
        assertTrue(viewModel.dedede.active.value)
    }

    @Test
    fun theTranscriptionIsOneGrowingWordOfDedede() {
        sendCheatCode()

        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)

        val said =
            composeRule
                .onNode(hasContentDescription("Them: Dedede", substring = true))
                .fetchSemanticsNode()
                .config[SemanticsProperties.ContentDescription]
                .single()
                .removePrefix("Them: ")
        assertTrue(said.length > "Dedede".length)
        assertTrue(said.matches(Regex("D(ed)*e?")))
    }

    @Test
    fun eachBannerShowsInTurnAsTheScreenFills() {
        sendCheatCode()

        assertEquals(listOf(BREACH, CRITICAL_MASS, EXCEEDED), runShow())
    }

    @Test
    fun hapticsTickThenSoundTheKlaxonThenBuzzBeforeTheShatter() {
        sendCheatCode()

        runShow()

        val klaxon = haptics.indexOf(HapticFeedbackType.SegmentTick)
        assertTrue(klaxon > 0)
        assertTrue(haptics.take(klaxon).all { it == HapticFeedbackType.SegmentFrequentTick })
        assertTrue(HapticFeedbackType.Confirm in haptics.drop(klaxon))
        assertTrue(haptics.takeLast(BUZZ_PULSES).all { it == HapticFeedbackType.LongPress })
    }

    @Test
    fun theScreenShattersOnceCriticalMassIsExceeded() {
        sendCheatCode()

        runShow { composeRule.onRoot().captureToImage() }
        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)

        shot()
    }

    @Test
    fun aTapClearsTheShow() {
        sendCheatCode()

        composeRule.onRoot().performTouchInput { click(center) }
        composeRule.mainClock.advanceTimeBy(STEP_MILLIS)

        assertFalse(viewModel.dedede.active.value)
        assertFalse(showing(BREACH))
    }

    @Test
    fun backClearsTheShow() {
        sendCheatCode()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.mainClock.advanceTimeBy(STEP_MILLIS)

        assertFalse(viewModel.dedede.active.value)
    }
}
