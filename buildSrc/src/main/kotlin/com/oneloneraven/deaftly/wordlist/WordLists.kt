package com.oneloneraven.deaftly.wordlist

import java.io.File

internal val SCOWL_TYPES = listOf("words", "contractions", "upper", "proper-names")
private const val MAX_LEVEL = 70

// House spellings override every variety: the replaced form is never shown, marked or suggested.
internal val HOUSE_SPELLINGS = mapOf("okay" to "ok")

fun withoutHouseReplaced(words: Map<String, Int>): Map<String, Int> = (words - HOUSE_SPELLINGS.keys).toSortedMap()

fun withHouseSpellings(conversions: Map<String, String>): Map<String, String> = (conversions + HOUSE_SPELLINGS).toSortedMap()

fun wordLevels(
    finalDir: File,
    categories: List<String>,
): Map<String, Int> {
    val levels = sortedMapOf<String, Int>()
    listedWords(finalDir, categories, SCOWL_TYPES) { word, level -> levels.merge(word.lowercase(), level, ::minOf) }
    return levels
}

internal fun listedWords(
    finalDir: File,
    categories: List<String>,
    types: List<String>,
    each: (String, Int) -> Unit,
) {
    finalDir.listFiles().orEmpty().forEach { file ->
        val category = file.name.substringBefore('-')
        val type = file.name.substringAfter('-').substringBefore('.')
        val level = file.name.substringAfterLast('.').toIntOrNull() ?: return@forEach
        if (category !in categories || type !in types || level > MAX_LEVEL) return@forEach
        file
            .readLines(Charsets.ISO_8859_1)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { each(it, level) }
    }
}

fun spellingConversions(
    varconLines: List<String>,
    column: Char,
    accepted: Set<String>,
): Map<String, String> {
    val targets = mutableMapOf<String, MutableSet<String>>()
    varconLines.map { it.substringBefore('|').trim() }.filter { it.isNotEmpty() && !it.startsWith('#') }.forEach { line ->
        val spellings = line.split(" / ").map(::parseSpelling)
        val target = preferredSpelling(spellings, column) ?: return@forEach
        spellings.forEach { targets.getOrPut(it.word.lowercase()) { mutableSetOf() } += target.lowercase() }
    }
    return targets
        .filter { (word, to) -> to.size == 1 && word !in accepted && to.single() in accepted }
        .mapValues { it.value.single() }
        .toSortedMap()
}

private data class Spelling(
    val word: String,
    val tags: List<String>,
)

private fun parseSpelling(part: String): Spelling {
    val tags =
        part
            .substringBefore(':')
            .trim()
            .split(' ')
            .filter { tag -> tag.isNotEmpty() && !tag[0].isDigit() }
    return Spelling(part.substringAfter(':').trim(), tags)
}

private fun preferredSpelling(
    spellings: List<Spelling>,
    column: Char,
): String? {
    val categories = spellings.flatMap { it.tags }.map { it[0] }.toSet()
    // VarCon leaves implied categories untagged: B implies Z, Z implies C and B implies D when those are absent.
    val chain =
        when (column) {
            'C' -> {
                if ('C' in categories) {
                    "C"
                } else if ('Z' in categories) {
                    "Z"
                } else {
                    "B"
                }
            }

            'D' -> {
                if ('D' in categories) "D" else "B"
            }

            else -> {
                column.toString()
            }
        }
    return spellings.firstOrNull { chain in it.tags }?.word
}

fun writeTable(
    file: File,
    rows: Map<String, Any>,
) {
    file.parentFile.mkdirs()
    file.bufferedWriter(Charsets.UTF_8).use { out -> rows.forEach { (key, value) -> out.write("$key\t$value\n") } }
}

fun writeLines(
    file: File,
    lines: Collection<String>,
) {
    file.parentFile.mkdirs()
    file.writeText(lines.joinToString("\n", postfix = "\n"))
}
