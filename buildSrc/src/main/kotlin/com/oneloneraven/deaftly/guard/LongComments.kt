package com.oneloneraven.deaftly.guard

private val BLOCKS = listOf("/*" to "*/", "<!--" to "-->")

fun longComments(
    source: String,
    lineMarker: String,
): List<Int> {
    val lines = source.lines().map { it.trim() }
    return lines.indices
        .filter { i ->
            val unfinishedBlock = BLOCKS.any { (open, close) -> lines[i].startsWith(open) && close !in lines[i] }
            val firstOfSeveral =
                lines[i].startsWith(lineMarker) &&
                    lines.getOrNull(i + 1)?.startsWith(lineMarker) == true &&
                    lines.getOrNull(i - 1)?.startsWith(lineMarker) != true
            unfinishedBlock || firstOfSeveral
        }.map { it + 1 }
}
