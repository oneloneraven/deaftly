package com.oneloneraven.deaftly.wordlist

import java.io.File

private const val ABBREVIATIONS = "abbreviations"

// SCOWL lists only the lowercase "cpd", cycles per day.
private val HOUSE_INITIALISMS = setOf("CPD")
private val INITIALISM = Regex("[A-Z]{2,}")
private val SHOWN_INITIALISM = Regex("[A-Z]{2,}('?s)?")

fun casedWords(finalDir: File): Set<String> {
    val listed = listedForms(finalDir, SCOWL_TYPES)
    val abbreviations = listedForms(finalDir, listOf(ABBREVIATIONS))
    val house = HOUSE_INITIALISMS.map { it.lowercase() }
    return (listed.keys + abbreviations.keys - HOUSE_SPELLINGS.values - house)
        .mapNotNull { word ->
            val form = (listed[word].orEmpty() + abbreviations[word].orEmpty()).singleOrNull()
            form?.takeIf { it != word && (word in listed || SHOWN_INITIALISM.matches(it)) }
        }.toSortedSet() + HOUSE_INITIALISMS
}

fun initialisms(finalDir: File): Set<String> =
    listedForms(finalDir, SCOWL_TYPES + ABBREVIATIONS)
        .values
        .flatten()
        .filter(INITIALISM::matches)
        .toSortedSet() + HOUSE_INITIALISMS

private fun listedForms(
    finalDir: File,
    types: List<String>,
): Map<String, Set<String>> {
    val forms = mutableMapOf<String, MutableSet<String>>()
    // Every variety counts, so "gray" and "honor" aren't taken for names in British English.
    val categories = VARIETIES.flatMap { it.scowlCategories }.distinct()
    listedWords(finalDir, categories, types) { word, _ -> forms.getOrPut(word.lowercase()) { mutableSetOf() } += word }
    return forms
}
