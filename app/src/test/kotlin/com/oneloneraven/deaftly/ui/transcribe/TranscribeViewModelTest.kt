package com.oneloneraven.deaftly.ui.transcribe

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.navigation.HeardLine
import com.oneloneraven.deaftly.navigation.HeardMark
import com.oneloneraven.deaftly.navigation.Route
import com.oneloneraven.deaftly.storage.SavedChatStore
import com.oneloneraven.deaftly.ui.chat.FakeSavedChatStore
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.chat.HangingAudio
import com.oneloneraven.deaftly.ui.chat.Heard
import com.oneloneraven.deaftly.ui.chat.testWriteScope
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
    ): TranscribeViewModel {
        val viewModel =
            TranscribeViewModel(
                settings,
                savedState,
                { FakeSpeechRecogniser(speech) },
                audio,
                store,
                testWriteScope,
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
            val viewModel = listening(listOf(SpeechEvent.Utterance("Any allergies?"), SpeechEvent.Partial("We also have")), audio)

            assertEquals(Route.Chat(heard = listOf(HeardLine("Any allergies?"), HeardLine("We also have"))), viewModel.continueAsChat())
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
            val savedState = SavedStateHandle()
            listening(listOf(SpeechEvent.Utterance("I can bouque a table")), HangingAudio(1), savedState, bouque).correctWord(0, 6, "book")

            val recreated = listening(emptyList(), HangingAudio(0), savedState)

            assertEquals(
                listOf(Heard("I can book a table", listOf(WordMark(6, 10, listOf("bouque", "back"), corrected = true)))),
                recreated.state.value.heard,
            )
        }

    @Test
    fun continuingCarriesTheMarks() =
        runTest {
            val viewModel = listening(listOf(SpeechEvent.Utterance("I can bouque a table")), mark = bouque)

            assertEquals(
                Route.Chat(heard = listOf(HeardLine("I can bouque a table", listOf(HeardMark(6, 12, listOf("book", "back")))))),
                viewModel.continueAsChat(),
            )
        }

    @Test
    fun savingKeepsEverythingTheySaidAsTheirMessagesInAChatOnYourTurn() =
        runTest {
            val store = FakeSavedChatStore()
            settings.updateChatProfile { it.copy(name = "Amira") }
            val speech = listOf(SpeechEvent.Utterance("I can bouque a table"), SpeechEvent.Partial("We also have"))
            val viewModel = listening(speech, mark = bouque, store = store)

            assertTrue(viewModel.save())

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

            settings.updateVoiceTyping { it.copy(keepScreenOn = false) }
            runCurrent()

            assertTrue(viewModel.state.value.voice.listening)
            assertFalse(viewModel.state.value.keepScreenOn)
        }
}
