package com.oneloneraven.deaftly.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.Composition
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.Draft
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.Participant
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.ui.conversation.ChatInsertions
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.startedWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelVoiceTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val store = FakeSavedChatStore()

    private fun TestScope.listening(
        speech: List<SpeechEvent?>,
        audio: HangingAudio,
        firstMessage: String? = null,
        settings: FakeSettingsRepository = FakeSettingsRepository(),
        mark: (SpeechEvent.Utterance) -> List<WordMark> = { emptyList() },
    ): ChatViewModel {
        val viewModel =
            ChatViewModel(
                settings,
                SavedStateHandle(),
                ChatOpening(listOfNotNull(firstMessage).map { FormattedText(it) }),
                ChatInsertions(),
                ChatStores(store, openChats(), CoroutineScope(UnconfinedTestDispatcher())),
                { FakeSpeechRecogniser(speech) },
                audio,
                StandardTestDispatcher(testScheduler),
                mark,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        viewModel.selectTurn(ParticipantId.B)
        viewModel.setListeningAllowed(foreground = true, permitted = true)
        viewModel.voice.turnOn()
        runCurrent()
        return viewModel
    }

    private fun ChatViewModel.draft(): Draft = assertIs<ChatUiState.Ready>(state.value).draft

    private fun ChatViewModel.conversation(): Conversation = assertIs<ChatUiState.Ready>(state.value).conversation

    private fun ChatViewModel.keepsScreenOn(): Boolean = assertIs<ChatUiState.Ready>(state.value).keepScreenOn

    @Test
    fun markedWordsCanBeCorrectedOrKept() =
        runTest {
            val viewModel =
                listening(listOf(SpeechEvent.Utterance("I can bouque a nite")), HangingAudio(1)) {
                    listOf(WordMark(6, 12, listOf("book")), WordMark(15, 19, listOf("night")))
                }

            viewModel.words.correct(0, 6, "book")
            viewModel.words.keep(0, 13)
            viewModel.words.correct(0, 99, "ignored")

            val message = viewModel.conversation().messages.single()
            assertEquals("I can book a nite", message.plainText)
            assertEquals(listOf(WordMark(6, 10, listOf("bouque"), corrected = true)), message.marks)
        }

    @Test
    fun utterancesAreAppendedAsTranscribedFromB() =
        runTest {
            val viewModel = listening(listOf(SpeechEvent.Utterance("Tuesday works")), HangingAudio(1))

            val message = viewModel.conversation().messages.single()
            assertEquals(ParticipantId.B, message.author)
            assertEquals("Tuesday works", message.plainText)
            assertTrue(message.transcribed)
        }

    @Test
    fun turningToAStopsListening() =
        runTest {
            val audio = HangingAudio(1)
            val viewModel = listening(listOf(SpeechEvent.Partial("Half a")), audio)
            assertTrue(audio.isOpen)

            viewModel.selectTurn(ParticipantId.A)
            runCurrent()

            assertFalse(audio.isOpen)
            val message = viewModel.conversation().messages.single()
            assertEquals(ParticipantId.B, message.author)
            assertEquals("Half a", message.plainText)
            assertTrue(viewModel.voice.state.value.on)
        }

    @Test
    fun returningToBListensAgain() =
        runTest {
            val audio = HangingAudio(0)
            val viewModel = listening(emptyList(), audio)
            viewModel.selectTurn(ParticipantId.A)
            runCurrent()
            assertEquals(1, audio.opened)

            viewModel.selectTurn(ParticipantId.B)
            runCurrent()

            assertEquals(2, audio.opened)
            assertTrue(audio.isOpen)
        }

    @Test
    fun notListeningInTheBackgroundOrWithoutPermission() =
        runTest {
            val audio = HangingAudio(0)
            val viewModel = listening(emptyList(), audio)

            viewModel.setListeningAllowed(foreground = false, permitted = true)
            runCurrent()
            assertFalse(audio.isOpen)

            viewModel.setListeningAllowed(foreground = true, permitted = false)
            runCurrent()
            assertFalse(audio.isOpen)
            assertEquals(1, audio.opened)
        }

    @Test
    fun whatTheySaidInTranscribeOpensAsTheirTranscribedMessagesOnTheirTurn() =
        runTest {
            val audio = HangingAudio(0)
            val said =
                listOf(Heard("Any allergies?"), Heard("We also have a vegan menu", listOf(WordMark(15, 20, listOf("vegetarian")))))
            val open = openChats(Conversation(Participant.defaultA(), Participant.defaultB()).startedWith(heard = said))
            val viewModel =
                ChatViewModel(
                    FakeSettingsRepository(),
                    SavedStateHandle(),
                    ChatOpening(listening = true),
                    ChatInsertions(),
                    ChatStores(store, open, CoroutineScope(UnconfinedTestDispatcher())),
                    { FakeSpeechRecogniser(emptyList()) },
                    audio,
                    StandardTestDispatcher(testScheduler),
                )
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
            viewModel.setListeningAllowed(foreground = true, permitted = true)
            runCurrent()

            val conversation = viewModel.conversation()
            assertEquals(listOf("Any allergies?", "We also have a vegan menu"), conversation.messages.map { it.plainText })
            assertTrue(conversation.messages.all { it.author == ParticipantId.B && it.transcribed })
            assertEquals(listOf(WordMark(15, 20, listOf("vegetarian"))), conversation.messages[1].marks)
            assertEquals(ParticipantId.B, conversation.turn)
            assertTrue(assertIs<ChatUiState.Ready>(viewModel.state.value).voice.on)
            assertTrue(audio.isOpen)
        }

    @Test
    fun keepsTheScreenOnOnlyWhileListening() =
        runTest {
            val viewModel = listening(emptyList(), HangingAudio(0))
            assertTrue(viewModel.keepsScreenOn())

            viewModel.selectTurn(ParticipantId.A)
            runCurrent()

            assertFalse(viewModel.keepsScreenOn())
        }

    @Test
    fun letsTheScreenDimWhenTheSettingIsOff() =
        runTest {
            val viewModel = listening(emptyList(), HangingAudio(0), settings = FakeSettingsRepository(keepScreenOn = false))

            assertTrue(viewModel.voice.state.value.listening)
            assertFalse(viewModel.keepsScreenOn())
        }
}
