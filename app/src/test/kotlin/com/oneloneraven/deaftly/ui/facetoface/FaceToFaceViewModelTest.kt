package com.oneloneraven.deaftly.ui.facetoface

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.navigation.StyledRange
import com.oneloneraven.deaftly.navigation.StyledText
import com.oneloneraven.deaftly.ui.chat.ChatInsertions
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FaceToFaceViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        saved: SavedStateHandle = SavedStateHandle(),
        profile: ChatProfile = ChatProfile(),
        insertions: ChatInsertions = ChatInsertions(),
    ) = FaceToFaceViewModel(FakeSettingsRepository(profile), saved, insertions)

    private fun FaceToFaceViewModel.type(text: String) = updateDraft(Composition(FormattedText(text)))

    private fun FaceToFaceViewModel.say(text: String) {
        type(text)
        send()
    }

    private fun FaceToFaceViewModel.sent() = state.value.messages.map { it.text }

    @Test
    fun startsEmptyInTheUsersChatColour() {
        val state = viewModel(profile = ChatProfile(colour = ColourRole.Green)).state.value

        assertTrue(state.messages.isEmpty())
        assertTrue(state.draft.isBlank)
        assertEquals(ColourRole.Green, state.own?.colour)
    }

    @Test
    fun sendingAppendsTheTrimmedMessageAndClearsTheDraft() {
        val viewModel = viewModel()

        viewModel.say("  Hello, I am deaf ")

        assertEquals(listOf("Hello, I am deaf"), viewModel.sent())
        assertEquals("", viewModel.state.value.draft.text)
    }

    @Test
    fun messagesStayInTheOrderTheyWereSent() {
        val viewModel = viewModel()

        listOf("One", "Two", "Three").forEach { viewModel.say(it) }

        assertEquals(listOf("One", "Two", "Three"), viewModel.sent())
    }

    @Test
    fun aBlankMessageIsNotSent() {
        val viewModel = viewModel()

        viewModel.say("   ")

        assertTrue(viewModel.sent().isEmpty())
        assertEquals("   ", viewModel.state.value.draft.text)
    }

    @Test
    fun messagesTheDraftAndTheirFormattingSurviveRecreation() {
        val saved = SavedStateHandle()
        val bold = FormattedText("No nuts", listOf(StyleRange(3, 7, SpanStyle.Bold)))
        val typing = Composition(FormattedText("And a tea", listOf(StyleRange(6, 9, SpanStyle.Highlight))))
        val first = viewModel(saved)
        first.updateDraft(Composition(bold))
        first.send()
        first.updateDraft(typing)

        val restored = viewModel(saved).state.value

        assertEquals(listOf(bold), restored.messages)
        assertEquals(typing, restored.draft)
    }

    @Test
    fun continuingCarriesTheMessagesInOrderTheUnsentTextAndTheFormatting() {
        val viewModel = viewModel()
        viewModel.say("Hello")
        viewModel.updateDraft(Composition(FormattedText("No nuts", listOf(StyleRange(3, 7, SpanStyle.Bold)))))
        viewModel.send()
        viewModel.updateDraft(Composition(FormattedText(" And a ", listOf(StyleRange(5, 6, SpanStyle.Italic)))))

        assertEquals(
            Route.Chat(
                listOf(StyledText("Hello"), StyledText("No nuts", listOf(StyledRange(3, 7, SpanStyle.Bold)))),
                StyledText("And a", listOf(StyledRange(4, 5, SpanStyle.Italic))),
            ),
            viewModel.continueAsChat(),
        )
    }

    @Test
    fun continuingWithNothingTypedCarriesNoDraft() {
        val viewModel = viewModel()
        viewModel.say("Hello")

        assertEquals(StyledText(), viewModel.continueAsChat().draft)
    }

    @Test
    fun anInsertedTemplateLandsAtTheCursorAndIsNotSent() {
        val insertions = ChatInsertions()
        val viewModel = viewModel(insertions = insertions)
        viewModel.updateDraft(Composition(FormattedText("Hello world")).select(5, 5))

        insertions.offer(", dear")

        assertEquals("Hello, dear world", viewModel.state.value.draft.text)
        assertTrue(viewModel.sent().isEmpty())
        assertNull(insertions.text.value)
    }
}
