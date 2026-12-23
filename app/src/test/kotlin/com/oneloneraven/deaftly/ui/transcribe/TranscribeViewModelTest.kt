package com.oneloneraven.deaftly.ui.transcribe

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.ChatStores
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.storage.SavedChatStore
import com.oneloneraven.deaftly.ui.chat.FakeSavedChatStore
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.chat.HangingAudio
import com.oneloneraven.deaftly.ui.chat.openChats
import com.oneloneraven.deaftly.ui.chat.testWriteScope
import com.oneloneraven.deaftly.ui.conversation.Heard
import com.oneloneraven.deaftly.ui.conversation.SaveProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class TranscribeViewModelTest {
    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val settings = FakeSettingsRepository()

    private fun TestScope.listening(
        speech: List<SpeechEvent?>,
        audio: HangingAudio = HangingAudio(speech.size),
        savedState: SavedStateHandle = SavedStateHandle(),
        mark: (SpeechEvent.Utterance) -> List<WordMark> = { emptyList() },
        store: SavedChatStore = FakeSavedChatStore(),
        open: OpenChats = openChats(),
    ): TranscribeViewModel {
        val viewModel =
            TranscribeViewModel(
                settings,
                savedState,
                { FakeSpeechRecogniser(speech) },
                audio,
                stores = ChatStores(store, open, testWriteScope),
                StandardTestDispatcher(testScheduler),
                mark,
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        viewModel.setListeningAllowed(true)
        runCurrent()
        return viewModel
    }

    @Test
    fun listensAsSoonAsItOpens() =
        runTest {
            val audio = HangingAudio(0)
            val viewModel = listening(emptyList(), audio)

            assertTrue(viewModel.state.value.voice.on)
            assertTrue(audio.isOpen)
        }

    @Test
    fun keepsEachUtteranceInOrder() =
        runTest {
            val viewModel = listening(listOf(SpeechEvent.Utterance("Hello there"), SpeechEvent.Utterance(" Table for two? ")))

            assertEquals(listOf(Heard("Hello there"), Heard("Table for two?")), viewModel.state.value.heard)
            assertFalse(viewModel.isEmpty)
        }

    @Test
    fun pausingStopsListeningAndResumingStartsAgain() =
        runTest {
            val audio = HangingAudio(0)
            val viewModel = listening(emptyList(), audio)

            viewModel.toggleListening()
            runCurrent()
            assertFalse(viewModel.state.value.voice.on)
            assertFalse(audio.isOpen)

            viewModel.toggleListening()
            runCurrent()
            assertTrue(viewModel.state.value.voice.on)
            assertTrue(audio.isOpen)
        }

    @Test
    fun aPauseSurvivesRecreation() =
        runTest {
            val savedState = SavedStateHandle()
            listening(emptyList(), HangingAudio(0), savedState).toggleListening()

            val recreated = listening(emptyList(), HangingAudio(0), savedState)

            assertFalse(recreated.state.value.voice.on)
        }

    @Test
    fun leavingTheScreenStopsTheMicrophone() =
        runTest {
            val audio = HangingAudio(0)
            val viewModel = listening(emptyList(), audio)

            viewModel.setListeningAllowed(false)
            runCurrent()

            assertFalse(audio.isOpen)
            assertTrue(viewModel.state.value.voice.on)
        }

    @Test
    fun continuingCarriesWhatTheySaidIncludingTheLiveLine() =
        runTest {
            val audio = HangingAudio(2)
            val open = openChats()
            val viewModel =
                listening(listOf(SpeechEvent.Utterance("Any allergies?"), SpeechEvent.Partial("We also have")), audio, open = open)

            viewModel.continueAsChat()

            val carried = assertNotNull(open.unfinished.value)
            assertEquals(ChatScreenKind.SideBySide, carried.screen)
            assertEquals(ParticipantId.B, carried.content.conversation.turn)
            assertEquals(
                listOf("Any allergies?", "We also have"),
                carried.content.conversation.messages
                    .map { it.plainText },
            )
            runCurrent()
            assertFalse(audio.isOpen)
        }

    private val bouque = { _: SpeechEvent.Utterance -> listOf(WordMark(6, 12, listOf("book", "back"))) }

    @Test
    fun unsureWordsAreMarkedAndCanBeCorrectedOrKept() =
        runTest {
            val viewModel =
                listening(listOf(SpeechEvent.Utterance("I can bouque a table"), SpeechEvent.Utterance("I can bouque it")), mark = bouque)

            viewModel.correctWord(0, 6, "book")
            viewModel.keepWord(1, 6)

            assertEquals(
                listOf(
                    Heard("I can book a table", listOf(WordMark(6, 10, listOf("bouque", "back"), corrected = true))),
                    Heard("I can bouque it"),
                ),
                viewModel.state.value.heard,
            )
        }

    @Test
    fun marksAndCorrectionsSurviveRecreation() =
        runTest {
            val open = openChats()
            listening(listOf(SpeechEvent.Utterance("I can bouque a table")), HangingAudio(1), mark = bouque, open = open)
                .correctWord(0, 6, "book")

            val recreated = listening(emptyList(), HangingAudio(0), open = open)

            assertEquals(
                listOf(Heard("I can book a table", listOf(WordMark(6, 10, listOf("bouque", "back"), corrected = true)))),
                recreated.state.value.heard,
            )
        }

    @Test
    fun continuingCarriesTheMarks() =
        runTest {
            val open = openChats()
            val viewModel = listening(listOf(SpeechEvent.Utterance("I can bouque a table")), mark = bouque, open = open)

            viewModel.continueAsChat()

            val message =
                assertNotNull(open.unfinished.value)
                    .content.conversation.messages
                    .single()
            assertEquals(listOf(WordMark(6, 12, listOf("book", "back"))), message.marks)
        }

    @Test
    fun savingKeepsEverythingTheySaidAsTheirMessagesInAChatOnYourTurn() =
        runTest {
            val store = FakeSavedChatStore()
            settings.updateChatProfile { it.copy(name = "Amira") }
            val speech = listOf(SpeechEvent.Utterance("I can bouque a table"), SpeechEvent.Partial("We also have"))
            val open = openChats()
            val viewModel = listening(speech, mark = bouque, store = store, open = open)

            viewModel.save.start()

            assertEquals(SaveProgress.Saved, viewModel.save.progress.value)
            assertNull(open.unfinished.value)

            val chat =
                assertNotNull(
                    store.load(
                        store.summaries.value
                            .single()
                            .id,
                    ),
                ).conversation
            assertEquals(listOf("I can bouque a table", "We also have"), chat.messages.map { it.plainText })
            assertEquals(setOf(ParticipantId.B), chat.messages.map { it.author }.toSet())
            assertEquals(listOf(WordMark(6, 12, listOf("book", "back"))), chat.messages.first().marks)
            assertEquals("Amira", chat.participantA.name)
            assertEquals(ParticipantId.A, chat.turn)
        }

    @Test
    fun flippingTheBannerIsRemembered() =
        runTest {
            val viewModel = listening(emptyList(), HangingAudio(0))

            viewModel.flipBanner()
            runCurrent()

            assertFalse(settings.transcribeBanner.first().facesThem)
            assertFalse(viewModel.state.value.bannerFacesThem)
        }

    @Test
    fun hidingTheBannerIsRemembered() =
        runTest {
            val viewModel = listening(emptyList(), HangingAudio(0))

            viewModel.toggleBanner()
            runCurrent()

            assertTrue(settings.transcribeBanner.first().hidden)
            assertTrue(viewModel.state.value.bannerHidden)
        }

    @Test
    fun keepsTheScreenOnOnlyWhileListening() =
        runTest {
            val viewModel = listening(emptyList(), HangingAudio(0))
            assertTrue(viewModel.state.value.keepScreenOn)

            viewModel.toggleListening()
            runCurrent()

            assertFalse(viewModel.state.value.keepScreenOn)
        }

    @Test
    fun letsTheScreenDimWhenTheSettingIsOff() =
        runTest {
            val viewModel = listening(emptyList(), HangingAudio(0))

            settings.updateTranscribeSettings { it.copy(keepScreenOn = false) }
            runCurrent()

            assertTrue(viewModel.state.value.voice.listening)
            assertFalse(viewModel.state.value.keepScreenOn)
        }
}
