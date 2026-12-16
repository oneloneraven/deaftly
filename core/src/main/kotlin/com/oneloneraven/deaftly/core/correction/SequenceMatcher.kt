package com.oneloneraven.deaftly.core.correction

internal data class Opcode(
    val equal: Boolean,
    val i1: Int,
    val i2: Int,
    val j1: Int,
    val j2: Int,
)

private class Bounds(
    val alo: Int,
    val ahi: Int,
    val blo: Int,
    val bhi: Int,
)

private data class Match(
    val i: Int,
    val j: Int,
    val size: Int,
)

// Python's difflib.SequenceMatcher(a, b, autojunk=False).get_opcodes(), ported exactly so candidates match the spike.
internal class SequenceMatcher(
    private val a: List<String>,
    private val b: List<String>,
) {
    private val positions: Map<String, List<Int>> = b.indices.groupBy { b[it] }

    fun opcodes(): List<Opcode> {
        var i = 0
        var j = 0
        val answer = ArrayList<Opcode>()
        for (block in matchingBlocks()) {
            if (i < block.i || j < block.j) answer += Opcode(false, i, block.i, j, block.j)
            i = block.i + block.size
            j = block.j + block.size
            if (block.size > 0) answer += Opcode(true, block.i, i, block.j, j)
        }
        return answer
    }

    private fun matchingBlocks(): List<Match> {
        val queue = ArrayDeque(listOf(Bounds(0, a.size, 0, b.size)))
        val blocks = ArrayList<Match>()
        while (queue.isNotEmpty()) {
            val r = queue.removeLast()
            val m = longestMatch(r)
            if (m.size > 0) {
                blocks += m
                if (r.alo < m.i && r.blo < m.j) queue.addLast(Bounds(r.alo, m.i, r.blo, m.j))
                if (m.i + m.size < r.ahi && m.j + m.size < r.bhi) queue.addLast(Bounds(m.i + m.size, r.ahi, m.j + m.size, r.bhi))
            }
        }
        blocks.sortWith(compareBy<Match>({ it.i }, { it.j }, { it.size }))
        return collapsed(blocks) + Match(a.size, b.size, 0)
    }

    private fun collapsed(blocks: List<Match>): List<Match> {
        val out = ArrayList<Match>()
        var current = Match(0, 0, 0)
        for (m in blocks) {
            current =
                if (current.i + current.size == m.i && current.j + current.size == m.j) {
                    current.copy(size = current.size + m.size)
                } else {
                    if (current.size > 0) out += current
                    m
                }
        }
        if (current.size > 0) out += current
        return out
    }

    private fun longestMatch(r: Bounds): Match {
        var best = Match(r.alo, r.blo, 0)
        var lengths = HashMap<Int, Int>()
        for (i in r.alo until r.ahi) {
            val next = HashMap<Int, Int>()
            for (j in positions[a[i]]
                .orEmpty()
                .asSequence()
                .dropWhile { it < r.blo }
                .takeWhile { it < r.bhi }) {
                val k = (lengths[j - 1] ?: 0) + 1
                next[j] = k
                if (k > best.size) best = Match(i - k + 1, j - k + 1, k)
            }
            lengths = next
        }
        return extended(best, r)
    }

    private fun extended(
        match: Match,
        r: Bounds,
    ): Match {
        var (i, j, size) = match
        while (i > r.alo && j > r.blo && a[i - 1] == b[j - 1]) {
            i--
            j--
            size++
        }
        while (i + size < r.ahi && j + size < r.bhi && a[i + size] == b[j + size]) size++
        return Match(i, j, size)
    }
}
