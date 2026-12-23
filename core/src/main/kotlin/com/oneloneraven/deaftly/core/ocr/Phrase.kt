package com.oneloneraven.deaftly.core.ocr

public data class PhraseWord(
    val text: String,
    val quad: Quad,
)

// Quads run from 0 to 1 across the part of the frame the user sees.
public data class Phrase(
    val id: Long,
    val text: String,
    val quad: Quad,
    val words: List<PhraseWord>,
)

public class DetectedPhrase(
    public val text: String,
    public val quad: Quad,
    public val words: List<PhraseWord>,
)
