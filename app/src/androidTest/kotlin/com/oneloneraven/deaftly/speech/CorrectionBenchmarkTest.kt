package com.oneloneraven.deaftly.speech

import android.os.Debug
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.SpeechEvent
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

// Times the correction model on the phone over the EdAcc development messages, with the marks the model reads.
@RunWith(AndroidJUnit4::class)
class CorrectionBenchmarkTest {
    private class Case(
        val text: String,
        val hypotheses: List<SpeechHypothesis>,
        val marks: Map<MarkingLevel, List<IntRange>>,
    )

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    private fun cases(): List<Case> {
        val lines =
            instrumentation.context.assets
                .open("correction/parity-edacc-dev.tsv")
                .bufferedReader()
                .readLines()
        val out = ArrayList<Case>()
        var current: Case? = null
        for (line in lines) {
            val f = line.split('\t')
            when (f[0]) {
                "M" -> {
                    Case(f[1], ArrayList(), HashMap()).also { out += it }.also { current = it }
                }

                "H" -> {
                    (current!!.hypotheses as MutableList) += SpeechHypothesis(f[2], f[1].toDouble().toFloat())
                }

                "K" -> {
                    (current!!.marks as MutableMap).getOrPut(MarkingLevel.valueOf(f[1])) { ArrayList() }.let {
                        (it as MutableList) += f[2].toInt() until f[3].toInt()
                    }
                }
            }
        }
        return out
    }

    @Test
    fun correctsEachMessageWellWithinTheTimeLimit() {
        val cases = cases()
        val context = instrumentation.targetContext
        val pssBefore = Debug.getPss()
        val loadStart = System.nanoTime()
        val corrector = loadCorrector(context)
        val loadMillis = (System.nanoTime() - loadStart) / NANOS_PER_MILLI
        val pssAfter = Debug.getPss()
        val markers = Markers(context, loadCasing(context)).also { it.prepare() }
        val correcting = ArrayList<Long>()
        val marking = ArrayList<Long>()
        var changed = 0
        repeat(ROUNDS) { round ->
            for (case in cases) {
                val markStart = System.nanoTime()
                val utterance = SpeechEvent.Utterance(case.text, case.hypotheses)
                listOf(MarkingLevel.Medium, MarkingLevel.Tight, MarkingLevel.UnknownWords).forEach { markers.spans(utterance, it) }
                val start = System.nanoTime()
                val out = corrector.correct(case.text, case.hypotheses) { case.marks[it].orEmpty() }
                val end = System.nanoTime()
                if (round == ROUNDS - 1) {
                    correcting += (end - start) / NANOS_PER_MICRO
                    marking += (start - markStart) / NANOS_PER_MICRO
                    if (out != case.text) changed++
                }
            }
        }
        val report =
            "messages ${cases.size}, changed $changed, load $loadMillis ms, PSS ${pssBefore / KB} -> ${pssAfter / KB} MB; " +
                "correct per message (us) ${summary(correcting)}; three marking passes per message (us) ${summary(marking)}"
        Log.i(TAG, report)
        println(report)
        assertTrue(correcting.max() < LIMIT_MICROS, report)
    }

    private fun summary(values: List<Long>): String {
        val sorted = values.sorted()
        return "median ${sorted[sorted.size / 2]}, p95 ${sorted[sorted.size * P95 / PERCENT]}, max ${sorted.last()}"
    }

    private companion object {
        const val TAG = "CorrectionBenchmark"
        const val ROUNDS = 2
        const val NANOS_PER_MICRO = 1_000L
        const val NANOS_PER_MILLI = 1_000_000L
        const val KB = 1_024
        const val P95 = 95
        const val PERCENT = 100
        const val LIMIT_MICROS = 20_000L
    }
}
