package com.oneloneraven.deaftly.speech

import android.content.Context
import android.content.res.AssetManager
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import com.oneloneraven.deaftly.core.speech.SpeechRecogniser
import java.io.IOException

internal const val PAUSE_SECONDS = 2.0f
internal const val ACTIVE_PATHS = 4
internal const val LONG_MESSAGE_SECONDS = 20.0f

internal data class SherpaConfig(
    val threads: Int = 2,
    val trailingSilenceSeconds: Float = PAUSE_SECONDS,
    val activePaths: Int = ACTIVE_PATHS,
    val longMessageSeconds: Float = LONG_MESSAGE_SECONDS,
    val modelDir: String = MODEL_DIR,
)

internal const val MODEL_DIR = "speech"

private const val ENCODER_PARAM_BYTES = 161_888L
private const val ENCODER_BIN_BYTES = 139_191_256L
private const val DECODER_PARAM_BYTES = 437L
private const val DECODER_BIN_BYTES = 520_200L
private const val JOINER_PARAM_BYTES = 488L
private const val JOINER_BIN_BYTES = 1_435_612L
private const val TOKENS_BYTES = 5_048L

private val MODEL_FILE_BYTES =
    mapOf(
        "encoder.ncnn.param" to ENCODER_PARAM_BYTES,
        "encoder.ncnn.bin" to ENCODER_BIN_BYTES,
        "decoder.ncnn.param" to DECODER_PARAM_BYTES,
        "decoder.ncnn.bin" to DECODER_BIN_BYTES,
        "joiner.ncnn.param" to JOINER_PARAM_BYTES,
        "joiner.ncnn.bin" to JOINER_BIN_BYTES,
        "tokens.txt" to TOKENS_BYTES,
    )

internal class SherpaSpeechRecogniser(
    context: Context,
    config: SherpaConfig = SherpaConfig(),
) : SpeechRecogniser {
    private val native = NativeSherpa()
    private var handle: Long
    private var continuing = false

    init {
        val assets = context.applicationContext.assets
        checkModel(context, config.modelDir)
        handle =
            native.create(
                assets,
                config.modelDir,
                config.threads,
                config.trailingSilenceSeconds,
                config.activePaths,
            )
        check(handle != 0L) { "The speech engine could not be created" }
        check(native.splitAfter(handle, config.longMessageSeconds)) { "The long message length must be positive" }
    }

    @Synchronized
    override fun accept(samples: FloatArray): SpeechEvent? {
        check(handle != 0L) { "The speech engine is closed" }
        val outcome = native.accept(handle, samples)
        if (outcome == NativeSherpa.NO_CHANGE) return null
        val text = toSentenceCase(native.text(handle), capitalise = !continuing).takeUnless(::isRunaway).orEmpty()
        return if (outcome == NativeSherpa.PARTIAL) {
            SpeechEvent.Partial(text)
        } else {
            continuing = outcome == NativeSherpa.SPLIT
            text.takeIf(String::isNotEmpty)?.let { SpeechEvent.Utterance(it, hypotheses()) }
        }
    }

    private fun hypotheses(): List<SpeechHypothesis> =
        native.hypothesisTexts(handle).zip(native.hypothesisScores(handle).asList()) { text, score ->
            SpeechHypothesis(text.trim().lowercase(), score)
        }

    @Synchronized
    override fun close() {
        if (handle == 0L) return
        native.release(handle)
        handle = 0L
    }

    private fun checkModel(
        context: Context,
        dir: String,
    ) {
        MODEL_FILE_BYTES.forEach { (name, bytes) ->
            val actual =
                try {
                    context.assets.open("$dir/$name", AssetManager.ACCESS_STREAMING).use { it.available().toLong() }
                } catch (_: IOException) {
                    -1L
                }
            check(actual == bytes) { "The speech model file $name is missing or the wrong size" }
        }
    }
}

internal fun toSentenceCase(
    raw: String,
    capitalise: Boolean = true,
): String {
    val lower = raw.trim().lowercase()
    if (lower.isEmpty()) return lower
    val words = lower.split(' ').map { if (it == "i" || it.startsWith("i'")) it.replaceFirstChar(Char::uppercaseChar) else it }
    val text = words.joinToString(" ")
    return if (capitalise) text.replaceFirstChar(Char::uppercaseChar) else text
}

private val REPEATED_UNIT = Regex("(.{1,4})\\1{7,}")

// A degenerate decode repeats one syllable inside a single "word"; real speech repeats whole words.
internal fun isRunaway(text: String): Boolean = text.lowercase().split(' ').any(REPEATED_UNIT::containsMatchIn)
