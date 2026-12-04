package com.oneloneraven.deaftly.core.marking

internal data class AlignedWord(
    val ref: Int?,
    val hyp: Int?,
)

internal fun alignWords(
    ref: List<String>,
    hyp: List<String>,
): List<AlignedWord> {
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
            val substitution = cost[i - 1][j - 1] + if (ref[i - 1] == hyp[j - 1]) 0 else 1
            cost[i][j] = minOf(substitution, cost[i - 1][j] + 1, cost[i][j - 1] + 1)
        }
    }
    val steps = ArrayList<AlignedWord>()
    var i = ref.size
    var j = hyp.size
    while (i > 0 || j > 0) {
        when {
            i > 0 && j > 0 && cost[i][j] == cost[i - 1][j - 1] + if (ref[i - 1] == hyp[j - 1]) 0 else 1 -> steps += AlignedWord(--i, --j)
            i > 0 && cost[i][j] == cost[i - 1][j] + 1 -> steps += AlignedWord(--i, null)
            else -> steps += AlignedWord(null, --j)
        }
    }
    return steps.asReversed()
}

internal fun editDistance(
    a: String,
    b: String,
): Int {
    var previous = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
        val current = IntArray(b.length + 1)
        current[0] = i
        for (j in 1..b.length) {
            current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
        }
        previous = current
    }
    return previous[b.length]
}
