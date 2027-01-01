package com.oneloneraven.deaftly.wordlist

import java.io.File

private const val MAX_FIELDS = 3

data class ExtraWord(
    val form: String,
    val level: Int,
    val varieties: Set<String>,
) {
    val lower: String = form.lowercase()
}

fun parseExtraWords(lines: List<String>): List<ExtraWord> {
    val known = VARIETIES.map { it.name }.toSet()
    val words =
        lines.filter { it.isNotBlank() }.map { line ->
            val fields = line.split('\t')
            val varieties = fields.getOrNull(2)?.split(',')?.toSet() ?: known
            require(fields.size in 2..MAX_FIELDS && known.containsAll(varieties)) { "Not a word, level and varieties: $line" }
            ExtraWord(fields[0], fields[1].toInt(), varieties)
        }
    val repeated = words.groupBy { it.lower }.filterValues { it.size > 1 }.keys
    require(repeated.isEmpty()) { "Listed more than once: $repeated" }
    return words
}

internal fun readExtraWords(file: File): List<ExtraWord> = parseExtraWords(file.readLines())

fun withExtraWords(
    levels: Map<String, Int>,
    extra: List<ExtraWord>,
    variety: String,
): Map<String, Int> {
    val all = levels.toSortedMap()
    extra.filter { variety in it.varieties }.forEach { all.merge(it.lower, it.level, ::minOf) }
    return all
}

fun withExtraForms(
    cased: Set<String>,
    extra: List<ExtraWord>,
): Set<String> {
    val decided = extra.map { it.lower }.toSet()
    val capitalised = extra.filter { it.form != it.lower }.map { it.form }
    return (cased.filter { it.lowercase() !in decided } + capitalised).toSortedSet()
}
