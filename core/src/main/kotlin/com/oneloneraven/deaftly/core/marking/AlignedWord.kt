package com.oneloneraven.deaftly.core.marking

internal data class AlignedWord(
    val ref: Int?,
    val hyp: Int?,
)

internal data class Difference(
    val heard: IntRange,
    val said: List<String>,
)

// Consecutive mismatches form one difference, so "book a" heard as "booker" stays a single phrase.
internal fun differences(
    ref: List<String>,
    hyp: List<String>,
): List<Difference> {
    val result = ArrayList<Difference>()
    var heard: IntRange? = null
    val said = ArrayList<String>()
    alignWords(ref, hyp).forEach { step ->
        if (step.ref != null && step.hyp != null && ref[step.ref] == hyp[step.hyp]) {
            heard?.let { result += Difference(it, said.toList()) }
            heard = null
            said.clear()
        } else {
            step.ref?.let { heard = (heard?.first ?: it)..it }
            step.hyp?.let { said += hyp[it] }
        }
    }
    heard?.let { result += Difference(it, said.toList()) }
    return result
}

internal fun alignWords(
    ref: List<String>,
    hyp: List<String>,
): List<AlignedWord> {
    val cost = alignmentCosts(ref, hyp)
    val steps = ArrayList<AlignedWord>()
    var i = ref.size
    var j = hyp.size
    while (i > 0 || j > 0) {
        val diagonal = i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + substitution(ref[i - 1], hyp[j - 1])
        when {
            diagonal -> steps += AlignedWord(--i, --j)
            i > 0 && cost[i][j] == cost[i - 1][j] + 1 -> steps += AlignedWord(--i, null)
            else -> steps += AlignedWord(null, --j)
        }
    }
    return steps.asReversed()
}

private fun alignmentCosts(
    ref: List<String>,
    hyp: List<String>,
): Array<IntArray> {
    val cost =
        Array(ref.size + 1) { i ->
            IntArray(hyp.size + 1) { j ->
                if (i == 0) {
                    j
                } else if (j == 0) {
                    i
                } else {
                    0
                }
            }
        }
    for (i in 1..ref.size) {
        for (j in 1..hyp.size) {
            cost[i][j] = minOf(cost[i - 1][j - 1] + substitution(ref[i - 1], hyp[j - 1]), cost[i - 1][j] + 1, cost[i][j - 1] + 1)
        }
    }
    return cost
}

private fun substitution(
    a: String,
    b: String,
): Int = if (a == b) 0 else 1
