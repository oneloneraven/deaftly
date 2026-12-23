package com.oneloneraven.deaftly.ui.transcribe

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.chat.testWriteScope
import com.oneloneraven.deaftly.ui.conversation.ChatSave
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.TranscriberState
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class TranscribeScreenTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun text(id: Int) = composeRule.activity.getString(id)

    private class Calls {
        var ended = 0
        var saved = 0
        var flipped = 0
        var bannerToggled = 0
        var toggled = 0
        var continued = 0
        var markingOpened = 0
        val corrections = mutableListOf<Triple<Int, Int, String>>()
        val kept = mutableListOf<Pair<Int, Int>>()
    }

    private fun show(
        state: TranscribeUiState,
        saves: Boolean = true,
    ): Calls = show(mutableStateOf(state), saves)

    private fun show(
        current: State<TranscribeUiState>,
        saves: Boolean = true,
    ): Calls {
        val calls = Calls()
        val save =
            ChatSave(testWriteScope) {
                calls.saved++
                saves
            }
        composeRule.setContent {
            AppTheme {
                val state = current.value
                TranscribeContent(
                    state,
                    null,
                    TranscribeActions(
                        onEnd = { calls.ended++ },
                        onFlip = { calls.flipped++ },
                        onToggleListening = { calls.toggled++ },
                        onContinue = { calls.continued++ },
                        isEmpty = { state.heard.isEmpty() && state.voice.live.isBlank() },
                        onCorrectWord = { id, start, word -> calls.corrections += Triple(id, start, word) },
                        onKeepWord = { id, start -> calls.kept += id to start },
                        onOpenTranscribeSettings = { calls.markingOpened++ },
                        onToggleBanner = { calls.bannerToggled++ },
                    ),
                    save,
                )
            }
        }
        return calls
    }

    @Test
    fun theMessageSaysWhatTheySayAppearsAboveWhenItFacesThem() {
        show(TranscribeUiState(voice = TranscriberState(on = true), bannerFacesThem = true))

        composeRule.onNodeWithText(text(R.string.listen_banner_above)).assertIsDisplayed()
    }

    @Test
    fun theMessageSaysWhatTheySayAppearsBelowWhenItFacesYou() {
        show(TranscribeUiState(voice = TranscriberState(on = true), bannerFacesThem = false))

        composeRule.onNodeWithText(text(R.string.listen_banner_below)).assertIsDisplayed()
    }

    @Test
    fun theThumbHidesTheMessageAndIsAFortyEightDpTarget() {
        val calls = show(TranscribeUiState(voice = TranscriberState(on = true)))

        composeRule
            .onNodeWithContentDescription(text(R.string.listen_banner_hide))
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()

        assertEquals(1, calls.bannerToggled)
    }

    @Test
    fun swipingUpOnTheThumbHidesTheMessageButSwipingDownDoesNot() {
        val calls = show(TranscribeUiState(voice = TranscriberState(on = true)))
        val thumb = composeRule.onNodeWithContentDescription(text(R.string.listen_banner_hide))

        thumb.performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertEquals(0, calls.bannerToggled)

        thumb.performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertEquals(1, calls.bannerToggled)
    }

    @Test
    fun aHiddenMessageLeavesTheThumbToShowItAgain() {
        val calls = show(TranscribeUiState(voice = TranscriberState(on = true), bannerHidden = true))

        composeRule.onNodeWithText(text(R.string.listen_banner_above)).assertDoesNotExist()
        composeRule.onNodeWithContentDescription(text(R.string.listen_banner_show)).performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        assertEquals(1, calls.bannerToggled)
    }

    @Test
    fun theHeaderOpensTranscribeSettings() {
        val calls = show(TranscribeUiState(voice = TranscriberState(on = true)))

        composeRule.onNodeWithContentDescription(text(R.string.transcribe_settings)).performClick()

        assertEquals(1, calls.markingOpened)
    }

    @Test
    fun endingWithNothingHeardLeavesStraightAway() {
        val calls = show(TranscribeUiState(voice = TranscriberState(on = true)))

        composeRule.onNodeWithContentDescription(text(R.string.listen_close)).performClick()

        assertEquals(1, calls.ended)
    }

    @Test
    fun savingEndsOnceItIsSaved() {
        val calls = show(TranscribeUiState(listOf(Heard("Table for two?")), TranscriberState(on = true)))

        composeRule.onNodeWithContentDescription(text(R.string.listen_close)).performClick()
        composeRule.onNodeWithText("Save this as a chat?").assertIsDisplayed()
        composeRule.onNodeWithText(text(R.string.chat_keep_confirm)).performClick()
        composeRule.waitForIdle()

        assertEquals(1, calls.saved)
        assertEquals(1, calls.ended)
    }

    @Test
    fun aFailedSaveSaysSoAndStays() {
        val calls = show(TranscribeUiState(listOf(Heard("Table for two?")), TranscriberState(on = true)), saves = false)

        composeRule.onNodeWithContentDescription(text(R.string.listen_close)).performClick()
        composeRule.onNodeWithText(text(R.string.chat_keep_confirm)).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(text(R.string.listen_keep_failed)).assertIsDisplayed()
        assertEquals(0, calls.ended)
    }

    @Test
    fun endingAfterTheySpokeAsksFirst() {
        val calls = show(TranscribeUiState(listOf(Heard("Table for two?")), TranscriberState(on = true)))

        composeRule.onNodeWithContentDescription(text(R.string.listen_close)).performClick()
        composeRule.onNodeWithText(text(R.string.listen_end_keep)).performClick()
        assertEquals(0, calls.ended)

        composeRule.onNodeWithContentDescription(text(R.string.listen_close)).performClick()
        composeRule.onNodeWithText(text(R.string.chat_keep_delete)).performClick()
        assertEquals(1, calls.ended)
        assertEquals(0, calls.saved)
    }

    @Test
    fun controlsReachTheirActions() {
        val calls = show(TranscribeUiState(voice = TranscriberState(on = true)))

        composeRule.onNodeWithContentDescription(text(R.string.listen_flip_to_you)).performClick()
        composeRule.onNodeWithContentDescription(text(R.string.listen_pause)).performClick()
        composeRule.onNodeWithText(text(R.string.continue_side_by_side)).performClick()

        assertEquals(1, calls.flipped)
        assertEquals(1, calls.toggled)
        assertEquals(1, calls.continued)
    }

    @Test
    fun listenIsOfferedWhenPausedAndDisabledWhenUnavailable() {
        show(TranscribeUiState(voice = TranscriberState(unavailable = true)))

        composeRule.onNodeWithContentDescription(text(R.string.listen_resume)).assertIsNotEnabled()
        composeRule.onNodeWithText(text(R.string.listen_unavailable)).assertExists()
    }

    private val bouque =
        TranscribeUiState(
            listOf(Heard("Hello"), Heard("I can bouque a table", listOf(WordMark(6, 12, listOf("book", "back"))))),
            TranscriberState(on = true),
        )

    @Test
    fun tappingAMarkedWordOffersAlternatives() {
        val calls = show(bouque)

        val node = composeRule.onNodeWithText("I can bouque a table", useUnmergedTree = true)
        val layouts = mutableListOf<TextLayoutResult>()
        check(
            node
                .fetchSemanticsNode()
                .config[SemanticsActions.GetTextLayoutResult]
                .action
                ?.invoke(layouts) == true,
        )
        node.performTouchInput { click(layouts.single().getBoundingBox(8).center) }
        composeRule.onNodeWithText("Might be").assertExists()
        composeRule.onNodeWithText("book").performClick()
        assertEquals(listOf(Triple(1, 6, "book")), calls.corrections)
    }

    @Test
    fun screenReadersHearTheWordsToCheckAndCanKeepThem() {
        val calls = show(bouque)

        val line = composeRule.onNodeWithContentDescription("I can bouque a table. Words to check: bouque")
        val check = line.fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "Check “bouque”" }
        composeRule.runOnIdle { check.action() }
        composeRule.onNodeWithText("Keep “bouque”").performClick()
        assertEquals(listOf(1 to 6), calls.kept)
    }

    private fun saying(
        lines: Int,
        live: String,
    ) = TranscribeUiState(heard = (1..lines).map { Heard("Line $it") }, voice = TranscriberState(on = true, live = live))

    private fun transcript() = composeRule.onNodeWithContentDescription(text(R.string.listen_transcript))

    private fun live(text: String) = composeRule.onNodeWithContentDescription(composeRule.activity.getString(R.string.listen_live, text))

    @Test
    fun liveTextStaysInViewWhileReadingTheEnd() {
        val state = mutableStateOf(saying(lines = 60, live = "and"))
        show(state)

        state.value = saying(lines = 61, live = "and then we")

        live("and then we").assertIsDisplayed()
    }

    @Test
    fun scrollingBackStaysPutWhileTheyKeepTalking() {
        val state = mutableStateOf(saying(lines = 60, live = "and"))
        show(state)
        transcript().performTouchInput { swipeDown() }
        composeRule.waitForIdle()

        state.value = saying(lines = 60, live = "and then")
        composeRule.waitForIdle()
        state.value = saying(lines = 61, live = "we")

        live("we").assertDoesNotExist()
    }

    @Test
    fun scrollingBackToTheEndFollowsThemAgain() {
        val state = mutableStateOf(saying(lines = 60, live = "and"))
        show(state)
        transcript().performTouchInput { swipeDown() }
        repeat(5) { transcript().performTouchInput { swipeUp() } }
        composeRule.waitForIdle()

        state.value = saying(lines = 62, live = "and then we")

        live("and then we").assertIsDisplayed()
    }
}
