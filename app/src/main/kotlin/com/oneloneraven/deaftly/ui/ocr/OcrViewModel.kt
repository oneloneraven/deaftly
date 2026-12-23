package com.oneloneraven.deaftly.ui.ocr

import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.ocr.BoundingBox
import com.oneloneraven.deaftly.core.ocr.LiveRecognition
import com.oneloneraven.deaftly.core.ocr.OcrSelection
import com.oneloneraven.deaftly.core.ocr.Phrase
import com.oneloneraven.deaftly.core.ocr.PhraseSelection
import com.oneloneraven.deaftly.core.ocr.RecognitionFrame
import com.oneloneraven.deaftly.core.ocr.TextRecogniser
import com.oneloneraven.deaftly.core.ocr.TextSelection
import com.oneloneraven.deaftly.ui.tryRecognition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

data class OcrUiState(
    val ready: Boolean = false,
    val unavailable: Boolean = false,
    val phrases: List<Phrase> = emptyList(),
    val selection: OcrSelection = OcrSelection(),
    val fieldText: String = "",
    val fieldLabel: String? = null,
    val freezeRequested: Boolean = false,
    val frozen: Boolean = false,
    val frozenImage: ImageBitmap? = null,
    val torchAvailable: Boolean = false,
    val torchOn: Boolean = false,
)

class OcrViewModel(
    private val createRecogniser: () -> TextRecogniser,
    private val captureFrame: (RecognitionFrame, BoundingBox?) -> ImageBitmap? = { _, _ -> null },
    private val loadFieldLabel: suspend () -> String? = { null },
) : ViewModel() {
    private val lock = Any()
    private var recogniser: TextRecogniser? = null
    private var live: LiveRecognition? = null

    @Volatile
    private var cleared = false
    private val mutableState = MutableStateFlow(OcrUiState())

    val state: StateFlow<OcrUiState> = mutableState

    init {
        viewModelScope.launch { mutableState.update { it.copy(fieldLabel = loadFieldLabel()) } }
        viewModelScope.launch(Dispatchers.Default) { load() }
    }

    private fun load() {
        val created =
            tryRecognition("Loading the text recogniser", createRecogniser).getOrElse {
                mutableState.update { it.copy(unavailable = true) }
                return
            }
        synchronized(lock) {
            if (cleared) {
                created.close()
            } else {
                recogniser = created
                live = LiveRecognition(created)
                mutableState.update { it.copy(ready = true) }
            }
        }
    }

    /** Called on the camera's analysis thread, one frame at a time; blocks until the frame is done. */
    fun analyse(
        frame: RecognitionFrame,
        crop: BoundingBox?,
    ) {
        if (cleared || mutableState.value.frozen) return
        val phrases = synchronized(lock) { live?.let { process(it, frame, crop) } } ?: return
        val snapshot = if (mutableState.value.freezeRequested) captureFrame(frame, crop) else null
        mutableState.update { state ->
            if (state.freezeRequested) {
                state.copy(phrases = phrases, freezeRequested = false, frozen = true, frozenImage = snapshot)
            } else {
                state.copy(phrases = phrases)
            }
        }
    }

    fun toggleFreeze() {
        mutableState.update { state ->
            when {
                state.frozen -> state.copy(frozen = false, frozenImage = null)
                else -> state.copy(freezeRequested = !state.freezeRequested)
            }
        }
    }

    fun toggleTorch() {
        mutableState.update { it.copy(torchOn = !it.torchOn) }
    }

    fun setTorchAvailable(available: Boolean) {
        mutableState.update { it.copy(torchAvailable = available, torchOn = it.torchOn && available) }
    }

    fun togglePhrase(id: Long) {
        mutableState.update { state ->
            val phrase = state.phrases.firstOrNull { it.id == id }
            if (phrase == null) {
                state
            } else {
                state.selection.toggled(phrase).let { state.copy(selection = it, fieldText = it.tappedText) }
            }
        }
    }

    fun selectRange(range: TextSelection) {
        mutableState.update { state ->
            val text = PhraseSelection.text(state.phrases, range)
            if (text == null) state else state.copy(selection = state.selection.dragged(range), fieldText = text)
        }
    }

    fun clearText() {
        mutableState.update { it.copy(selection = OcrSelection(), fieldText = "") }
    }

    fun editText(text: String) {
        mutableState.update { it.copy(fieldText = text) }
    }

    override fun onCleared() {
        cleared = true
        // Closing waits for the frame being read, and has to happen after this screen's own scope has ended.
        CoroutineScope(Dispatchers.Default).launch {
            synchronized(lock) {
                live = null
                recogniser?.close()
                recogniser = null
            }
        }
    }
}

private fun process(
    live: LiveRecognition,
    frame: RecognitionFrame,
    crop: BoundingBox?,
): List<Phrase>? = tryRecognition("Reading a camera frame") { runBlocking { live.process(frame, crop) } }.getOrNull()
