package com.oneloneraven.deaftly.ui.conversation

import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.AudioUnavailableException
import com.oneloneraven.deaftly.core.speech.FakeAudioSource
import com.oneloneraven.deaftly.core.speech.FakeSpeechRecogniser
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import com.oneloneraven.deaftly.ui.chat.HangingAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TranscriberTest {
    private val utterances = mutableListOf<String>()
    private val heard = mutableListOf<Heard>()
    private val created = mutableListOf<FakeSpeechRecogniser>()

    private fun TestScope.transcriber(
        script: List<SpeechEvent?> = emptyList(),
        audio: com.oneloneraven.deaftly.core.speech.AudioSource = HangingAudio(script.size),
        savedState: SavedStateHandle = SavedStateHandle(),
        create: () -> SpeechRecogniser = { FakeSpeechRecogniser(script).also(created::add) },
        mark: (SpeechEvent.Utterance) -> List<WordMark> = { emptyList() },
    ): Transcriber {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return Transcriber(savedState, CoroutineScope(dispatcher), dispatcher, create, audio, mark) {
            utterances += it.text
            heard += it
        }
    }

    @Test
    fun utterancesCarryTheirMarks() =
        runTest {
            val utterance = SpeechEvent.Utterance("I can bouque", listOf(SpeechHypothesis("i can bouque", -1f)))
            val voice = transcriber(listOf(utterance), mark = { listOf(WordMark(6, 12, listOf(it.hypotheses.size.toString()))) })

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertEquals(listOf(Heard("I can bouque", listOf(WordMark(6, 12, listOf("1"))))), heard)
        }

    @Test
    fun anUtteranceStillArrivesWhenMarkingFails() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Utterance("I can bouque")), mark = { error("No word list") })

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertEquals(listOf(Heard("I can bouque")), heard)
            assertEquals(false, voice.state.value.unavailable)
        }

    @Test
    fun pauseSendsAnUtterance() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Partial("yeah"), SpeechEvent.Utterance("Yeah")))

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertEquals(listOf("Yeah"), utterances)
            assertEquals("", voice.state.value.live)
        }

    @Test
    fun partialsShowAsLiveText() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Partial("yeah")))

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertEquals("yeah", voice.state.value.live)
            assertTrue(utterances.isEmpty())
        }

    @Test
    fun shortUtterancesAreKept() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Utterance("Tuesday")))

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertEquals(listOf("Tuesday"), utterances)
        }

    @Test
    fun blankUtterancesAreDropped() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Utterance("  ")))

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertTrue(utterances.isEmpty())
        }

    @Test
    fun turnAwayMidUtteranceCommitsAsB() =
        runTest {
            val audio = HangingAudio(1)
            val voice = transcriber(listOf(SpeechEvent.Partial("I was going to")), audio)
            voice.turnOn()
            voice.update(true)
            runCurrent()

            voice.update(false)
            runCurrent()

            assertEquals(listOf("I was going to"), utterances)
            assertFalse(voice.state.value.listening)
            assertTrue(voice.state.value.on)
            assertEquals("", voice.state.value.live)
            assertFalse(audio.isOpen)
        }

    @Test
    fun stopBeforeEndCommitsLiveText() =
        runTest {
            val audio = HangingAudio(1)
            val voice = transcriber(listOf(SpeechEvent.Partial("Could I just")), audio)
            voice.turnOn()
            voice.update(true)
            runCurrent()

            voice.stop()
            runCurrent()

            assertEquals(listOf("Could I just"), utterances)
            assertTrue(voice.state.value.on)
            assertFalse(audio.isOpen)
        }

    @Test
    fun stoppingTwiceSendsTheLiveTextOnce() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Partial("Could I just")))
            voice.turnOn()
            voice.update(true)
            runCurrent()

            voice.stop()
            voice.update(false)
            voice.turnOff()
            runCurrent()

            assertEquals(listOf("Could I just"), utterances)
        }

    @Test
    fun turningOffClosesTheEngine() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Partial("a")))
            voice.turnOn()
            voice.update(true)
            runCurrent()

            voice.turnOff()
            runCurrent()

            assertTrue(created.single().isClosed)
            assertFalse(voice.state.value.on)

            voice.turnOn()
            runCurrent()

            assertEquals(2, created.size)
            assertFalse(created.last().isClosed)
        }

    @Test
    fun failedStartTurnsOffAndFlagsFailure() =
        runTest {
            val voice = transcriber(audio = FakeAudioSource(failWith = AudioUnavailableException()))

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertFalse(voice.state.value.on)
            assertTrue(voice.state.value.unavailable)
            assertFalse(voice.state.value.listening)
            assertTrue(created.single().isClosed)
        }

    @Test
    fun aRecogniserThatFailsToLoadTurnsOffAndFlagsFailure() =
        runTest {
            val voice = transcriber(create = { error("model missing") })

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertFalse(voice.state.value.on)
            assertTrue(voice.state.value.unavailable)
        }

    @Test
    fun turningOnAgainClearsTheFailure() =
        runTest {
            val voice = transcriber(create = { error("model missing") })
            voice.turnOn()
            voice.update(true)
            runCurrent()

            voice.turnOn()

            assertFalse(voice.state.value.unavailable)
            assertTrue(voice.state.value.on)
        }

    @Test
    fun theFailureClearsWhenListeningCanStartAgain() =
        runTest {
            val voice = transcriber(create = { error("model missing") })
            voice.turnOn()
            voice.update(true)
            runCurrent()

            voice.update(false)
            assertTrue(voice.state.value.unavailable)
            voice.update(true)

            assertFalse(voice.state.value.unavailable)
            assertFalse(voice.state.value.on)
        }

    @Test
    fun restoredOnStateWaitsForResume() =
        runTest {
            val audio = HangingAudio(0)
            val voice = transcriber(audio = audio, savedState = SavedStateHandle(mapOf("transcribing" to true)))
            runCurrent()

            assertTrue(voice.state.value.on)
            assertFalse(voice.state.value.listening)
            assertEquals(0, audio.opened)

            voice.update(true)
            runCurrent()

            assertEquals(1, audio.opened)
            assertTrue(voice.state.value.listening)
        }

    @Test
    fun notListeningWhileOff() =
        runTest {
            val audio = HangingAudio(0)
            val voice = transcriber(audio = audio)

            voice.update(true)
            runCurrent()

            assertEquals(0, audio.opened)
            assertFalse(voice.state.value.listening)
        }

    @Test
    fun onIsSavedAndNothingElse() =
        runTest {
            val saved = SavedStateHandle()
            val voice = transcriber(savedState = saved)

            voice.turnOn()
            voice.update(true)

            assertEquals(setOf("transcribing"), saved.keys())
            assertEquals(true, saved.get<Boolean>("transcribing"))
        }

    @Test
    fun aPartialDoesNotReappearAfterStopping() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Partial("one"), SpeechEvent.Partial("one two")), HangingAudio(2))
            voice.turnOn()
            voice.update(true)
            voice.stop()
            runCurrent()

            assertEquals("", voice.state.value.live)
            assertTrue(utterances.isEmpty())
        }

    @Test
    fun theMicrophoneOpensBeforeTheEngineHasLoaded() =
        runTest {
            val audio = HangingAudio(2)
            var openWhenLoading: Boolean? = null
            val voice =
                transcriber(
                    script = listOf(SpeechEvent.Partial("hello"), SpeechEvent.Utterance("Hello")),
                    audio = audio,
                    create = {
                        openWhenLoading = audio.isOpen
                        FakeSpeechRecogniser(listOf(SpeechEvent.Partial("hello"), SpeechEvent.Utterance("Hello")))
                    },
                )

            voice.turnOn()
            voice.update(true)
            runCurrent()

            assertEquals(true, openWhenLoading)
            assertEquals(listOf("Hello"), utterances)
        }

    @Test
    fun hearingStartsWithTheFirstAudioAndEndsWhenListeningStops() =
        runTest {
            val voice = transcriber(audio = HangingAudio(1))

            voice.turnOn()
            voice.update(true)
            assertTrue(voice.state.value.listening)
            assertFalse(voice.state.value.hearing)

            runCurrent()
            assertTrue(voice.state.value.hearing)

            voice.update(false)
            assertFalse(voice.state.value.hearing)
        }

    @Test
    fun theEngineIsNeverClosedOnTheCallersThread() =
        runTest {
            val endings = listOf<Transcriber.() -> Unit>({ turnOff() }, { stop() }, { close() })
            endings.forEach { end ->
                val voice = transcriber(listOf(SpeechEvent.Partial("a")))
                voice.turnOn()
                voice.update(true)
                runCurrent()

                voice.end()
                assertFalse(created.last().isClosed)

                runCurrent()
                assertTrue(created.last().isClosed)
            }
        }

    @Test
    fun aFailureLogsItsTypeAndNothingThatWasSaid() =
        runTest {
            val voice = transcriber(listOf(SpeechEvent.Utterance("Private words")), mark = { error("Private words") })

            voice.turnOn()
            voice.update(true)
            runCurrent()

            val logged = ShadowLog.getLogsForTag("Recognition").map { it.msg }
            assertEquals(listOf("Marking words failed: IllegalStateException"), logged)
        }
}
