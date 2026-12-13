package com.oneloneraven.deaftly.speech

import android.os.Debug
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.math.exp

// Spike #481: times the correction model's trees on the phone and checks they match Python's probabilities.
@RunWith(AndroidJUnit4::class)
class TreeModelBenchmarkTest {
    private class Tree(
        val feature: IntArray,
        val threshold: DoubleArray,
        val left: IntArray,
        val right: IntArray,
        val leaf: BooleanArray,
        val value: DoubleArray,
        val missingLeft: BooleanArray,
    ) {
        fun score(x: DoubleArray): Double {
            var n = 0
            while (!leaf[n]) {
                val v = x[feature[n]]
                n = if (v.isNaN()) (if (missingLeft[n]) left[n] else right[n]) else if (v <= threshold[n]) left[n] else right[n]
            }
            return value[n]
        }
    }

    @Test
    fun benchmarkTrees() {
        val arguments = InstrumentationRegistry.getArguments()
        assumeTrue(arguments.getString("treeBench") == "true")
        val root = checkNotNull(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null))
        val pssBefore = Debug.getPss()
        val loadStart = SystemClock.elapsedRealtimeNanos()
        val json = JSONObject(File(root, "bench/tree-model.json").readText())
        val baseline = json.getDouble("baseline")
        val trees = json.getJSONArray("trees").let { arr ->
            List(arr.length()) { i ->
                val t = arr.getJSONObject(i)
                fun ints(k: String) = t.getJSONArray(k).let { a -> IntArray(a.length()) { a.getInt(it) } }
                fun doubles(k: String) = t.getJSONArray(k).let { a -> DoubleArray(a.length()) { a.getDouble(it) } }
                Tree(ints("f"), doubles("t"), ints("l"), ints("r"), ints("leaf").map { it == 1 }.toBooleanArray(),
                    doubles("v"), ints("ml").map { it == 1 }.toBooleanArray())
            }
        }
        val loadMs = (SystemClock.elapsedRealtimeNanos() - loadStart) / 1e6
        val rows = File(root, "bench/tree-features.csv").readLines().filter { it.isNotBlank() }
            .map { line -> line.split(",").map(String::toDouble) }
        val xs = rows.map { it.dropLast(1).toDoubleArray() }
        val expected = rows.map { it.last() }
        var worst = 0.0
        repeat(3) { xs.forEach { x -> trees.sumOf { it.score(x) } } }
        val start = SystemClock.elapsedRealtimeNanos()
        val rounds = 20
        repeat(rounds) {
            xs.forEachIndexed { i, x ->
                val p = 1 / (1 + exp(-(baseline + trees.sumOf { it.score(x) })))
                worst = maxOf(worst, abs(p - expected[i]))
            }
        }
        val perCandidateUs = (SystemClock.elapsedRealtimeNanos() - start) / 1e3 / (rounds * xs.size)
        val pssAfter = Debug.getPss()
        val line = "treeBench candidates=${xs.size} trees=${trees.size} loadMs=$loadMs perCandidateUs=$perCandidateUs " +
            "maxProbDiff=$worst pssBeforeKb=$pssBefore pssAfterKb=$pssAfter"
        Log.i("TreeBench", line)
        File(root, "bench/result.txt").writeText(line + "\n")
        check(worst < 1e-6) { "Phone probabilities differ from Python by $worst" }
    }
}
