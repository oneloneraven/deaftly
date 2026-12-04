package com.oneloneraven.deaftly.speech

import android.content.Context
import com.oneloneraven.deaftly.core.spelling.EnglishVariety
import com.oneloneraven.deaftly.core.spelling.SpellingConverter

internal const val WORD_LIST_DIR = "wordlist"

internal fun englishVariety(context: Context): EnglishVariety {
    val locale = context.resources.configuration.locales[0]
    return EnglishVariety.forLocale(locale.language, locale.country)
}

internal fun loadSpelling(
    context: Context,
    variety: EnglishVariety = englishVariety(context),
): SpellingConverter =
    context.assets
        .open("$WORD_LIST_DIR/${variety.assetName}-spelling.tsv")
        .bufferedReader()
        .useLines(SpellingConverter::parse)
