package com.oneloneraven.deaftly.core.correction

import com.oneloneraven.deaftly.core.text.withStraightApostrophes
import com.oneloneraven.deaftly.core.text.withoutAccents

internal data class ScoringToken(
    val word: String,
    val start: Int,
    val end: Int,
)

private val TOKEN = Regex("[a-z0-9']+")

private val SAME = mapOf("ok" to "okay", "alright" to "all right")

private val CONTRACTIONS =
    mapOf(
        "there'll" to "there will",
        "i'm" to "i am",
        "it's" to "it is",
        "don't" to "do not",
        "we're" to "we are",
        "they're" to "they are",
        "can't" to "cannot",
        "won't" to "will not",
        "isn't" to "is not",
        "that's" to "that is",
        "we'll" to "we will",
        "i'll" to "i will",
        "you're" to "you are",
        "didn't" to "did not",
        "doesn't" to "does not",
        "wasn't" to "was not",
        "i've" to "i have",
        "we've" to "we have",
        "couldn't" to "could not",
        "wouldn't" to "would not",
        "aren't" to "are not",
        "there's" to "there is",
        "let's" to "let us",
        "he's" to "he is",
        "she's" to "she is",
        "what's" to "what is",
        "haven't" to "have not",
        "shouldn't" to "should not",
        "you've" to "you have",
        "they've" to "they have",
        "you'll" to "you will",
        "they'll" to "they will",
        "he'll" to "he will",
        "she'll" to "she will",
        "i'd" to "i would",
        "you'd" to "you would",
        "he'd" to "he would",
        "she'd" to "she would",
        "we'd" to "we would",
        "they'd" to "they would",
        "weren't" to "were not",
        "hasn't" to "has not",
        "hadn't" to "had not",
        "who's" to "who is",
        "where's" to "where is",
        "how's" to "how is",
        "here's" to "here is",
        "y'all" to "you all",
        "gonna" to "going to",
        "wanna" to "want to",
        "gotta" to "got to",
        "cos" to "because",
    )

// What the correction model was trained to count, so changing it means training the model again.
internal val MODEL_FILLERS = setOf("um", "uh", "ah", "er", "erm", "hmm", "mm", "mhm", "eh", "uhm", "hm")

// The research scoring tokens (#466): lowercased, contractions expanded, British spelling; spans point into the folded text.
internal fun scoringTokens(
    text: String,
    spelling: (String) -> String,
): List<ScoringToken> {
    val lower = withStraightApostrophes(withoutAccents(text).lowercase())
    return TOKEN
        .findAll(lower)
        .flatMap { match ->
            normalised(match.value).map {
                ScoringToken(
                    spelling(it),
                    match.range.first,
                    match.range.last + 1,
                )
            }
        }.toList()
}

private fun normalised(word: String): List<String> {
    var w = word.trimStart('\'')
    if (w.endsWith("'") && !w.endsWith("s'")) w = w.trimEnd('\'')
    if (w.isEmpty()) return emptyList()
    w = SAME[w] ?: w
    w = CONTRACTIONS[w] ?: w
    return w.split(' ')
}
