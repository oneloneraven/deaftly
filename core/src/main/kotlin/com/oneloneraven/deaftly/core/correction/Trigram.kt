package com.oneloneraven.deaftly.core.correction

import java.io.InputStream
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

private const val UNKNOWN_LOG_PROBABILITY = -7.0
private const val ORDER = 3
private const val TOP_BUCKET = 3
private const val DISCOUNT_COUNTS = 4
private const val DEFAULT_DISCOUNT = 0.5
private const val CACHE_LIMIT = 50_000

private class History {
    var total = 0
    val buckets = IntArray(TOP_BUCKET + 1)
}

// Interpolated modified Kneser-Ney over trigram counts, as tools/research-448/kn.py computes it, in log10.
internal class Trigram(
    trigrams: Map<List<String>, Int>,
) {
    private val counts: List<Map<List<String>, Int>>
    private val histories: List<Map<List<String>, History>>
    private val discounts: List<DoubleArray>
    private val vocabulary: Set<String>
    private val cache = HashMap<List<String>, Double>()

    init {
        val bigrams = continuation(trigrams)
        val unigrams = continuation(bigrams)
        counts = listOf(unigrams, bigrams, trigrams)
        histories = counts.map(::histories)
        discounts = counts.map(::discounts)
        vocabulary = unigrams.keys.mapTo(HashSet()) { it[0] }
    }

    val unigramCounts: Map<String, Int> = counts[0].mapKeys { it.key[0] }

    fun logp(
        word: String,
        context: List<String>,
    ): Double {
        if (word !in vocabulary) return UNKNOWN_LOG_PROBABILITY
        val padded = List(max(0, 2 - context.size)) { "<s>" } + context.takeLast(2)
        return log10(probability(word, padded))
    }

    private fun probability(
        word: String,
        context: List<String>,
    ): Double {
        val key = context + word
        cache[key]?.let { return it }
        val n = context.size + 1
        val lower = if (n > 1) probability(word, context.drop(1)) else 1.0 / vocabulary.size
        val h = histories[n - 1][context]
        val p =
            if (h == null || h.total == 0) {
                lower
            } else {
                val d = discounts[n - 1]
                val c = counts[n - 1][key] ?: 0
                val gamma = (d[1] * h.buckets[1] + d[2] * h.buckets[2] + d[TOP_BUCKET] * h.buckets[TOP_BUCKET]) / h.total
                max(c - d[min(c, TOP_BUCKET)], 0.0) / h.total + gamma * lower
            }
        // Bounded so a long session cannot grow it without limit; the values only save recomputing.
        if (cache.size >= CACHE_LIMIT) cache.clear()
        cache[key] = p
        return p
    }

    companion object {
        fun read(input: InputStream): Trigram {
            val trigrams = HashMap<List<String>, Int>()
            input.bufferedReader().forEachLine { line ->
                val (gram, count) = line.split('\t')
                trigrams[gram.split(' ')] = count.toInt()
            }
            check(trigrams.keys.all { it.size == ORDER }) { "Every line must hold a trigram" }
            return Trigram(trigrams)
        }
    }
}

// How many distinct words precede each shorter n-gram: the lower orders' continuation counts.
private fun continuation(counts: Map<List<String>, Int>): Map<List<String>, Int> {
    val out = LinkedHashMap<List<String>, Int>()
    for (key in counts.keys) out.merge(key.drop(1), 1, Int::plus)
    return out
}

private fun histories(counts: Map<List<String>, Int>): Map<List<String>, History> {
    val out = HashMap<List<String>, History>()
    for ((key, v) in counts) {
        val h = out.getOrPut(key.dropLast(1)) { History() }
        h.total += v
        h.buckets[min(v, TOP_BUCKET)]++
    }
    return out
}

private fun discounts(counts: Map<List<String>, Int>): DoubleArray {
    val n = IntArray(DISCOUNT_COUNTS + 1)
    for (v in counts.values) if (v <= DISCOUNT_COUNTS) n[v]++
    val y = if (n[1] + 2 * n[2] > 0) n[1].toDouble() / (n[1] + 2 * n[2]) else DEFAULT_DISCOUNT
    return DoubleArray(TOP_BUCKET + 1) { k ->
        when {
            k == 0 -> 0.0
            n[k] == 0 -> DEFAULT_DISCOUNT
            else -> max(0.0, min(k.toDouble(), k - (k + 1) * y * n[k + 1] / n[k]))
        }
    }
}
