package com.oneloneraven.deaftly.core.text

import java.text.Normalizer

private val COMBINING_MARKS = Regex("\\p{Mn}+")

internal fun withoutAccents(text: String): String = COMBINING_MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFKD), "")

internal fun withStraightApostrophes(text: String): String = text.replace('’', '\'')
