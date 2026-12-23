package com.oneloneraven.deaftly.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.RichText
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.ui.conversation.ChatInsertions
import com.oneloneraven.deaftly.ui.conversation.SaveProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelKeepingTest {
    private val store = FakeSavedChatStore()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        savedChatId: String? = null,
        savedState: SavedStateHandle = SavedStateHandle(),
        open: OpenChats = openChats(),
    ) = ChatViewModel(
        FakeSettingsRepository(),
        savedState,
        ChatOpening(savedChatId = savedChatId),
        ChatInsertions(),
        ChatStores(store, open, CoroutineScope(UnconfinedTestDispatcher())),
        ::silentRecogniser,
        silentAudio(),
    )

    private fun ChatViewModel.type(text: String) = setDraft(Composition().withText(text, text.length, text.length))

    private fun ChatViewModel.conversation(): Conversation = assertIs<ChatUiState.Ready>(state.value).conversation

    private fun ChatViewModel.kept(): Boolean = assertIs<ChatUiState.Ready>(state.value).kept

    private suspend fun ChatViewModel.stored(): Conversation? = keeper.keptId.value?.let { store.load(it)?.conversation }

    private fun TestScope.collect(viewModel: ChatViewModel) =
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }

    @Test
    fun savingEndsTheUnfinishedCopyWithoutWaitingForTheScreen() =
        runTest {
            val open = openChats()
            val viewModel = viewModel(open = open)
            viewModel.type("Hello")
            viewModel.send()
            assertNotNull(open.unfinished.value)

            viewModel.save.start()

            assertEquals(SaveProgress.Saved, viewModel.save.progress.value)
            assertNull(open.unfinished.value)
        }

    @Test
    fun everyChangeToAKeptChatIsSaved() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)
            viewModel.type("Hello")
            viewModel.send()
            viewModel.keeper.keep(viewModel.conversation())

            viewModel.type("Second")
            viewModel.send()
            assertEquals(viewModel.conversation(), viewModel.stored())
            viewModel.deleteMessage(0)
            assertEquals(viewModel.conversation(), viewModel.stored())
            viewModel.people.update(Participant(ParticipantId.B, ColourRole.Blue, "Kwame"))
            assertEquals(viewModel.conversation(), viewModel.stored())
            viewModel.selectTurn(ParticipantId.A)
            assertEquals(viewModel.conversation(), viewModel.stored())
            assertTrue(viewModel.kept())
        }

    @Test
    fun anUnkeptChatIsNeverSaved() =
        runTest {
            val viewModel = viewModel()
            collect(viewModel)

            viewModel.type("Hello")
            viewModel.send()
            viewModel.type("Again")
            viewModel.send()

            assertEquals(0, store.saves)
            assertFalse(viewModel.kept())
        }

    @Test
    fun reopeningRestoresTheConversationAndIsKept() =
        runTest {
            val id = store.newId()
            val saved =
                Conversation(Participant(ParticipantId.A, ColourRole.Red, "Amira"), Participant(ParticipantId.B, ColourRole.Blue, "Kwame"))
                    .append(RichText.spans("See you at 6"))
                    .withTurn(ParticipantId.B)
            store.save(id, saved)

            val viewModel = viewModel(savedChatId = id)
            collect(viewModel)

            assertEquals(saved, viewModel.conversation())
            assertTrue(viewModel.kept())
        }

    @Test
    fun reopeningAMissingChatStartsAFreshUnkeptOne() =
        runTest {
            val viewModel = viewModel(savedChatId = store.newId())
            collect(viewModel)

            assertEquals(Conversation(Participant.defaultA(), Participant.defaultB()), viewModel.conversation())
            assertFalse(viewModel.kept())
        }

    @Test
    fun aReopenedChatSurvivesProcessDeathWithItsChangesAndStaysKept() =
        runTest {
            val id = store.newId()
            store.save(id, Conversation(Participant.defaultA(), Participant.defaultB("Kwame")).append(RichText.spans("See you at 6")))
            val savedState = SavedStateHandle()
            val first = viewModel(savedChatId = id, savedState = savedState)
            collect(first)
            first.type("On my way")
            first.send()

            val restored = viewModel(savedChatId = id, savedState = savedState)
            collect(restored)

            assertEquals(first.conversation(), restored.conversation())
            assertTrue(restored.kept())
            assertEquals(restored.conversation(), restored.stored())
        }

    @Test
    fun aReopenedChatIsNotAlsoHeldAsAnUnfinishedOneButItsDraftSurvives() =
        runTest {
            val id = store.newId()
            store.save(id, Conversation(Participant.defaultA(), Participant.defaultB()).append(RichText.spans("See you at 6")))
            val savedState = SavedStateHandle()
            val open = openChats()
            val first = viewModel(savedChatId = id, savedState = savedState, open = open)
            collect(first)
            first.type("On my")

            val restored = viewModel(savedChatId = id, savedState = savedState, open = open)
            collect(restored)

            assertNull(open.unfinished.value)
            assertEquals("On my", assertIs<ChatUiState.Ready>(restored.state.value).draft.text)
        }

    @Test
    fun endingAChatLeavesNothingUnfinishedAndLateChangesAreIgnored() =
        runTest {
            val open = openChats()
            val viewModel = viewModel(open = open)
            collect(viewModel)
            viewModel.type("Hello")
            viewModel.send()
            assertEquals(
                viewModel.conversation(),
                open.unfinished.value
                    ?.content
                    ?.conversation,
            )

            viewModel.session.end()
            viewModel.type("Too late")

            assertNull(open.unfinished.value)
        }
}
