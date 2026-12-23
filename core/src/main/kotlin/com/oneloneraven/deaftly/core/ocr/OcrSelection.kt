package com.oneloneraven.deaftly.core.ocr

public data class TappedLine(
    val phraseId: Long,
    val text: String,
)

public data class OcrSelection(
    val lines: List<TappedLine> = emptyList(),
    val range: TextSelection? = null,
) {
    val isEmpty: Boolean get() = lines.isEmpty() && range == null

    val tappedText: String get() = lines.joinToString(" ") { it.text }

    public fun isTapped(phraseId: Long): Boolean = lines.any { it.phraseId == phraseId }

    public fun toggled(phrase: Phrase): OcrSelection =
        when {
            range != null -> OcrSelection(lines = listOf(TappedLine(phrase.id, phrase.text)))
            isTapped(phrase.id) -> copy(lines = lines.filterNot { it.phraseId == phrase.id })
            else -> copy(lines = lines + TappedLine(phrase.id, phrase.text))
        }

    public fun dragged(range: TextSelection): OcrSelection = OcrSelection(range = range)

    public fun runs(phrases: List<Phrase>): List<SelectedRun> =
        range?.let { PhraseSelection.runs(phrases, it) }
            ?: phrases.filter { isTapped(it.id) }.map { SelectedRun(it, 0, it.words.lastIndex) }

    public fun handleRange(phrases: List<Phrase>): TextSelection? =
        range ?: lines.singleOrNull()?.let { tapped -> phrases.firstOrNull { it.id == tapped.phraseId } }?.let(PhraseSelection::wholePhrase)
}
