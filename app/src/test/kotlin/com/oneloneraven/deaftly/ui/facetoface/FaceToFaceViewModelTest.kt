package com.oneloneraven.deaftly.ui.facetoface

import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.SpanStyle
import com.oneloneraven.deaftly.core.chat.StyleRange
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.chat.openChats
import com.oneloneraven.deaftly.ui.conversation.ChatInsertions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FaceToFaceViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        open: OpenChats = openChats(),
        profile: ChatProfile = ChatProfile(),
        insertions: ChatInsertions = ChatInsertions(),
    ) = FaceToFaceViewModel(FakeSettingsRepository(profile), open, insertions)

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
        val open = openChats()
        val bold = FormattedText("No nuts", listOf(StyleRange(3, 7, SpanStyle.Bold)))
        val typing = Composition(FormattedText("And a tea", listOf(StyleRange(6, 9, SpanStyle.Highlight))))
        val first = viewModel(open)
        first.updateDraft(Composition(bold))
        first.send()
        first.updateDraft(typing)

        val restored = viewModel(open).state.value

        assertEquals(listOf(bold), restored.messages)
        assertEquals(typing, restored.draft)
    }

    @Test
    fun continuingCarriesTheMessagesInOrderTheUnsentTextAndTheFormatting() =
        runTest {
            val open = openChats()
            val viewModel = viewModel(open, ChatProfile("Amira"))
            val noNuts = FormattedText("No nuts", listOf(StyleRange(3, 7, SpanStyle.Bold)))
            viewModel.say("Hello")
            viewModel.updateDraft(Composition(noNuts))
            viewModel.send()
            viewModel.updateDraft(Composition(FormattedText(" And a ", listOf(StyleRange(5, 6, SpanStyle.Italic)))))

            viewModel.continueAsChat()

            val carried = assertNotNull(open.unfinished.value)
            assertEquals(ChatScreenKind.SideBySide, carried.screen)
            assertEquals("Amira", carried.content.conversation.participantA.name)
            assertEquals(ParticipantId.B, carried.content.conversation.turn)
            assertEquals(
                listOf(FormattedText("Hello"), noNuts),
                carried.content.conversation.messages
                    .map { FormattedText.of(it.spans) },
            )
            assertEquals(
                FormattedText("And a", listOf(StyleRange(4, 5, SpanStyle.Italic))),
                carried.content.drafts
                    .getValue(ParticipantId.A)
                    .composition.content,
            )
        }

    @Test
    fun continuingWithNothingTypedLeavesNothingUnfinished() =
        runTest {
            val open = openChats()

            viewModel(open).continueAsChat()

            assertNull(open.unfinished.value)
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
