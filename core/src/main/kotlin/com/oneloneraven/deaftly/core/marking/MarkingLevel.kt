package com.oneloneraven.deaftly.core.marking

public enum class MarkingLevel(
    internal val marksUnknownWords: Boolean,
    internal val disagreementMargin: Float?,
) {
    Off(marksUnknownWords = false, disagreementMargin = null),
    UnknownWords(marksUnknownWords = true, disagreementMargin = null),
    Tight(marksUnknownWords = true, disagreementMargin = 1f),
    Medium(marksUnknownWords = true, disagreementMargin = 2f),
    ;

    public companion object {
        public val Default: MarkingLevel = Tight
    }
}
