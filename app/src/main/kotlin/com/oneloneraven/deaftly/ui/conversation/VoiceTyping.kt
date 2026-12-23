package com.oneloneraven.deaftly.ui.conversation

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.WordMark
import com.oneloneraven.deaftly.core.speech.AudioSource
import com.oneloneraven.deaftly.core.speech.AudioUnavailableException
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import com.oneloneraven.deaftly.ui.tryRecognition
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

private const val VOICE_TYPING_KEY = "voice_typing"

data class Heard(
    val text: String,
    val marks: List<WordMark> = emptyList(),
)

data class VoiceTypingState(
    val on: Boolean = false,
    val listening: Boolean = false,
    val hearing: Boolean = false,
    val live: String = "",
    val unavailable: Boolean = false,
)

class VoiceTyping(
    private val savedState: SavedStateHandle,
    private val scope: CoroutineScope,
    private val work: CoroutineDispatcher,
    private val createRecogniser: () -> SpeechRecogniser,
    private val audio: AudioSource,
    private val mark: (SpeechEvent.Utterance) -> List<WordMark> = { emptyList() },
    private val trace: (String) -> Unit = {},
    private val onUtterance: (Heard) -> Unit,
) : AutoCloseable {
    private val mutableState = MutableStateFlow(VoiceTypingState(on = savedState[VOICE_TYPING_KEY] ?: false))
    val state: StateFlow<VoiceTypingState> = mutableState

    private val lock = Any()
    private var recogniser: SpeechRecogniser? = null
    private var job: Job? = null
    private var canListen = false

    @Volatile
    private var generation = 0

    fun turnOn(tapped: Boolean = false) {
        if (tapped) trace("tapped start")
        trace("turned on")
        setOn(true)
        mutableState.update { it.copy(unavailable = false) }
        reconcile()
    }

    fun turnOff(tapped: Boolean = false) {
        if (tapped) trace("tapped stop")
        trace("turned off")
        stop()
        closeRecogniser()
        setOn(false)
    }

    fun update(canListen: Boolean = this.canListen) {
        if (canListen && !this.canListen) mutableState.update { it.copy(unavailable = false) }
        if (canListen != this.canListen) trace(if (canListen) "can listen" else "cannot listen")
        this.canListen = canListen
        reconcile()
    }

    override fun close() {
        stop()
        closeRecogniser()
    }

    private fun setOn(on: Boolean) {
        mutableState.update { it.copy(on = on) }
        savedState[VOICE_TYPING_KEY] = on
    }

    private fun reconcile() {
        val shouldListen = mutableState.value.on && canListen
        if (shouldListen && job == null) {
            startListening()
        } else if (!shouldListen && job != null) {
            stop()
        }
    }

    private fun startListening() {
        val id = ++generation
        trace("listening started")
        mutableState.update { it.copy(listening = true, hearing = false, live = "") }
        job =
            scope.launch {
                tryRecognition("Transcribe") {
                    // The microphone opens before the engine loads, so speech that starts at once is held, not lost.
                    val chunks =
                        capture(audio) {
                            if (id == generation) {
                                trace("microphone started")
                                mutableState.update { it.copy(hearing = true) }
                            }
                        }
                    val engine = withContext(work) { obtain(id) }
                    chunks.consumeEach { samples ->
                        val event = withContext(work) { engine.accept(samples) }
                        if (id != generation) return@consumeEach
                        if (event is SpeechEvent.Partial) {
                            mutableState.update { it.copy(live = event.text) }
                        } else if (event is SpeechEvent.Utterance && event.text.isNotBlank()) {
                            mutableState.update { it.copy(live = event.text) }
                            val marks = withContext(work) { tryRecognition("Marking words") { mark(event) }.getOrDefault(emptyList()) }
                            if (id != generation) return@consumeEach
                            mutableState.update { it.copy(live = "") }
                            onUtterance(Heard(event.text, marks))
                        } else if (event is SpeechEvent.Utterance) {
                            mutableState.update { it.copy(live = "") }
                        }
                    }
                    if (id == generation) stop()
                }.onFailure {
                    trace("unavailable")
                    if (id == generation) {
                        stop()
                        closeRecogniser()
                        setOn(false)
                        mutableState.update { it.copy(unavailable = true) }
                    }
                }
            }
    }

    private fun obtain(id: Int): SpeechRecogniser {
        synchronized(lock) { recogniser }?.let { return it }
        val created = createRecogniser()
        val wanted = synchronized(lock) { (id == generation).also { if (it) recogniser = created } }
        if (!wanted) {
            created.close()
            throw CancellationException("Listening was stopped while the engine loaded")
        }
        return created
    }

    fun stop() {
        if (job != null) trace("listening stopped")
        generation++
        job?.cancel()
        job = null
        val live = mutableState.value.live
        mutableState.update { it.copy(listening = false, hearing = false, live = "") }
        if (live.isNotBlank()) {
            closeRecogniser()
            onUtterance(Heard(live))
        }
    }

    private fun closeRecogniser() {
        val closing = synchronized(lock) { recogniser.also { recogniser = null } } ?: return
        // Closing waits for the sound being recognised, and has to happen even once the screen has gone.
        CoroutineScope(work).launch { closing.close() }
    }
}

fun VoiceTyping.toggle() = if (state.value.on) turnOff(tapped = true) else turnOn(tapped = true)

private fun CoroutineScope.capture(
    audio: AudioSource,
    onFirstAudio: () -> Unit,
): ReceiveChannel<FloatArray> {
    val chunks = Channel<FloatArray>(Channel.UNLIMITED)
    var first = true
    launch(start = CoroutineStart.UNDISPATCHED) {
        audio
            .chunks()
            .onCompletion { cause -> chunks.close(cause?.asAudioFailure()) }
            .catch { }
            .collect { samples ->
                if (first) {
                    first = false
                    onFirstAudio()
                }
                chunks.send(samples)
            }
    }
    return chunks
}

private fun Throwable.asAudioFailure(): Throwable? =
    when (this) {
        is CancellationException -> null
        is SecurityException -> AudioUnavailableException("Microphone permission missing", this)
        else -> this
    }
