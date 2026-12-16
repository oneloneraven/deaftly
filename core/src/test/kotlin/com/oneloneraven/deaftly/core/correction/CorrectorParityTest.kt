package com.oneloneraven.deaftly.core.correction

import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.speech.SpeechHypothesis
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// The Python spike's output on every EdAcc development message (tools/research-448/export_489.py).
class CorrectorParityTest {
    private class Expected(
        val edit: Edit,
        val features: DoubleArray,
        val probability: Double,
    )

    private class Case(
        val text: String,
        val hypotheses: List<SpeechHypothesis>,
        val marks: Map<MarkingLevel, List<Span>>,
        val tokens: List<String>,
        val candidates: List<Expected>,
    )

    private val spelling = HashMap<String, String>()

    private val corrector by lazy { assetCorrector { spelling[it] ?: it } }

    private val cases: List<Case> by lazy {
        val lines = GZIPInputStream(javaClass.getResourceAsStream("/correction/parity-edacc-dev.tsv.gz")!!).bufferedReader().readLines()
        val out = ArrayList<Case>()
        var i = 0
        while (lines[i].startsWith("S\t")) {
            val (_, us, gb) = lines[i++].split('\t')
            spelling[us] = gb
        }
        while (i < lines.size) {
            val text = lines[i++].removePrefix("M\t")
            val hyps = ArrayList<SpeechHypothesis>()
            val marks = HashMap<MarkingLevel, MutableList<Span>>()
            while (lines[i].startsWith("H\t")) {
                val (_, score, h) = lines[i++].split('\t', limit = 3)
                hyps += SpeechHypothesis(h, score.toDouble().toFloat())
            }
            while (lines[i].startsWith("K\t")) {
                val k = lines[i++].split('\t')
                marks.getOrPut(MarkingLevel.valueOf(k[1])) { ArrayList() } += Span(k[2].toInt(), k[3].toInt())
            }
            val tokens = lines[i++].removePrefix("T\t").split(' ').filter(String::isNotEmpty)
            val cands = ArrayList<Expected>()
            while (i < lines.size && lines[i].startsWith("C\t")) {
                val c = lines[i++].split('\t')
                cands +=
                    Expected(
                        Edit(c[1].toInt(), c[2].toInt(), c[3].split(' ').filter(String::isNotEmpty)),
                        c[4].split(',').map(String::toDouble).toDoubleArray(),
                        c[5].toDouble(),
                    )
            }
            out += Case(text, hyps, marks, tokens, cands)
        }
        out
    }

    @Test
    fun coversEveryDevelopmentMessage() {
        assertEquals(1609, cases.size)
        assertEquals(4907, cases.sumOf { it.candidates.size })
    }

    @Test
    fun tokensAndCandidatesMatchThePythonSpike() {
        for (case in cases) {
            val message = message(case.text, case.hypotheses, case.marks) { spelling[it] ?: it }
            assertEquals(case.tokens, message.words, case.text)
            val scored = corrector.scored(message)
            assertEquals(case.candidates.map { it.edit }, scored.map { it.edit }, case.text)
        }
    }

    @Test
    fun featuresAndProbabilitiesMatchThePythonSpike() {
        var worstFeature = 0.0
        var worstProbability = 0.0
        for (case in cases) {
            val message = message(case.text, case.hypotheses, case.marks) { spelling[it] ?: it }
            for (expected in case.candidates) {
                val features = corrector.features(message, expected.edit)
                features.indices.forEach { worstFeature = maxOf(worstFeature, abs(features[it] - expected.features[it])) }
                worstProbability = maxOf(worstProbability, abs(corrector.probability(expected.features) - expected.probability))
            }
        }
        assertTrue(worstFeature < 1e-9, "worst feature difference $worstFeature")
        assertTrue(worstProbability < 1e-12, "worst probability difference $worstProbability")
    }

    @Test
    fun choosesTheSameEditsAsThePythonSpike() {
        var applied = 0
        for (case in cases) {
            val message = message(case.text, case.hypotheses, case.marks) { spelling[it] ?: it }
            val python = corrector.chosen(case.candidates.map { Scored(it.edit, it.probability) })
            assertEquals(python, corrector.chosen(corrector.scored(message)), case.text)
            applied += python.size
        }
        assertEquals(83, applied)
    }
}

internal fun assetCorrector(spelling: (String) -> String = { it }): Corrector {
    val dir = File("../app/src/main/assets/correction")
    return Corrector.read(
        GZIPInputStream(File(dir, "trees.tsv.gz").inputStream()),
        GZIPInputStream(File(dir, "trigram.tsv.gz").inputStream()),
        spelling,
    )
}
