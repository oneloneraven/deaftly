package com.oneloneraven.deaftly.wordlist

data class Variety(
    val name: String,
    val varconColumn: Char,
    val scowlCategories: List<String>,
)

val VARIETIES =
    listOf(
        Variety("american", 'A', listOf("english", "american", "variant_1")),
        Variety("british", 'B', listOf("english", "british", "british_variant_1")),
        Variety("canadian", 'C', listOf("english", "canadian", "canadian_variant_1")),
        Variety("australian", 'D', listOf("english", "australian", "australian_variant_1")),
    )
