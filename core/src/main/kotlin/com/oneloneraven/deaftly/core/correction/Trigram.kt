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
private const val ID_BITS = 20
private const val ORDER_SHIFT = 60
private const val START = "<s>"

// Word ids packed into one Long, last word in the lowest bits.
private fun pack(ids: IntArray): Long = ids.fold(0L) { key, id -> (key shl ID_BITS) or id.toLong() }

// Sorted keys with their values, looked up by binary search, so the counts take little memory.
private class Table(
    entries: Map<Long, Int>,
) {
    val keys: LongArray = entries.keys.sorted().toLongArray()
    val values: IntArray = IntArray(keys.size) { entries.getValue(keys[it]) }

    fun index(key: Long): Int = keys.binarySearch(key)

    operator fun get(key: Long): Int = index(key).let { if (it >= 0) values[it] else 0 }
}

// For each context: the total count after it, and how many words follow it once, twice and three times or more.
private class Histories(
    counts: Table,
) {
    private val table: Table
    private val buckets: Array<IntArray>

    init {
        val totals = HashMap<Long, Int>()
        val raw = HashMap<Long, IntArray>()
        counts.keys.forEachIndexed { i, key ->
            val context = key ushr ID_BITS
            val v = counts.values[i]
            totals.merge(context, v, Int::plus)
            raw.getOrPut(context) { IntArray(TOP_BUCKET + 1) }[min(v, TOP_BUCKET)]++
        }
        table = Table(totals)
        buckets = Array(table.keys.size) { raw.getValue(table.keys[it]) }
    }

    fun total(context: Long): Int = table[context]

    fun bucket(
        context: Long,
        k: Int,
    ): Int = table.index(context).let { if (it >= 0) buckets[it][k] else 0 }
}

// Interpolated modified Kneser-Ney over trigram counts, as tools/research-448/kn.py computes it, in log10.
internal class Trigram(
    private val ids: Map<String, Int>,
    trigrams: Map<Long, Int>,
) {
    private val unknown = ids.size
    private val counts: List<Table>
    private val histories: List<Histories>
    private val discounts: List<DoubleArray>
    private val vocabulary: Int
    private val inVocabulary = BooleanArray(ids.size + 1)
    private val cache = HashMap<Long, Double>()

    init {
        val bigrams = continuation(trigrams.keys, ORDER)
        val unigrams = continuation(bigrams.keys, ORDER - 1)
        counts = listOf(Table(unigrams), Table(bigrams), Table(trigrams))
        histories = counts.map(::Histories)
        discounts = listOf(unigrams.values, bigrams.values, trigrams.values).map(::discounts)
        unigrams.keys.forEach { inVocabulary[it.toInt()] = true }
        vocabulary = unigrams.size
    }

    fun continuationCount(word: String): Int = ids[word]?.let { counts[0][it.toLong()] } ?: 0

    fun logp(
        word: String,
        context: List<String>,
    ): Double {
        val w = id(word)
        if (!inVocabulary[w]) return UNKNOWN_LOG_PROBABILITY
        val padded = List(max(0, 2 - context.size)) { START } + context.takeLast(2)
        return log10(probability(w, IntArray(padded.size) { id(padded[it]) }))
    }

    private fun id(word: String) = ids[word] ?: unknown

    private fun probability(
        word: Int,
        context: IntArray,
    ): Double {
        val n = context.size + 1
        val gram = pack(context + word)
        val cacheKey = (n.toLong() shl ORDER_SHIFT) or gram
        cache[cacheKey]?.let { return it }
        val lower = if (n > 1) probability(word, context.copyOfRange(1, context.size)) else 1.0 / vocabulary
        val history = pack(context)
        val total = histories[n - 1].total(history)
        val p =
            if (total == 0) {
                lower
            } else {
                val d = discounts[n - 1]
                val h = histories[n - 1]
                val c = counts[n - 1][gram]
                val gamma =
                    (d[1] * h.bucket(history, 1) + d[2] * h.bucket(history, 2) + d[TOP_BUCKET] * h.bucket(history, TOP_BUCKET)) / total
                max(c - d[min(c, TOP_BUCKET)], 0.0) / total + gamma * lower
            }
        // Bounded so a long session cannot grow it without limit; the values only save recomputing.
        if (cache.size >= CACHE_LIMIT) cache.clear()
        cache[cacheKey] = p
        return p
    }

    companion object {
        fun read(input: InputStream): Trigram {
            val ids = HashMap<String, Int>()
            val trigrams = HashMap<Long, Int>()
            input.bufferedReader().forEachLine { line ->
                val (gram, count) = line.split('\t')
                val words = gram.split(' ')
                check(words.size == ORDER) { "Every line must hold a trigram" }
                trigrams[pack(IntArray(ORDER) { ids.getOrPut(words[it]) { ids.size } })] = count.toInt()
            }
            return Trigram(ids, trigrams)
        }
    }
}

// How many distinct words precede each shorter n-gram: the lower orders' continuation counts.
private fun continuation(
    keys: Collection<Long>,
    order: Int,
): Map<Long, Int> {
    val mask = (1L shl (ID_BITS * (order - 1))) - 1
    val out = HashMap<Long, Int>()
    for (key in keys) out.merge(key and mask, 1, Int::plus)
    return out
}

private fun discounts(values: Collection<Int>): DoubleArray {
    val n = IntArray(DISCOUNT_COUNTS + 1)
    for (v in values) if (v <= DISCOUNT_COUNTS) n[v]++
    val y = if (n[1] + 2 * n[2] > 0) n[1].toDouble() / (n[1] + 2 * n[2]) else DEFAULT_DISCOUNT
    return DoubleArray(TOP_BUCKET + 1) { k ->
        when {
            k == 0 -> 0.0
            n[k] == 0 -> DEFAULT_DISCOUNT
            else -> max(0.0, min(k.toDouble(), k - (k + 1) * y * n[k + 1] / n[k]))
        }
    }
}
