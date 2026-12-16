package com.oneloneraven.deaftly.core.correction

private class Word(
    val start: Int,
    val end: Int,
    val first: Int,
    val last: Int,
)

// Applies token edits to the shown text. Words an edit does not touch keep their shown form; new words are written as the
// engine's guess wrote them, in the user's spelling, lowercase except "I", and the message keeps its capital first letter.
internal fun rendered(
    text: String,
    tokens: List<ScoringToken>,
    edits: List<Edit>,
    written: (Edit) -> List<String>? = { null },
): String {
    val shownWords = words(tokens)
    val wordOf = IntArray(tokens.size)
    shownWords.forEachIndexed { w, word -> for (t in word.first..word.last) wordOf[t] = w }
    var out = text
    for (edit in edits.sortedWith(compareByDescending<Edit> { it.start }.thenByDescending { it.end })) {
        val midWord = edit.start == edit.end && edit.start in 1 until tokens.size && wordOf[edit.start - 1] == wordOf[edit.start]
        val words = written(edit) ?: edit.words
        val (from, to, replacement) =
            if (edit.start < edit.end || midWord) {
                val first = shownWords[wordOf[edit.start]]
                val last = shownWords[wordOf[if (midWord) edit.start else edit.end - 1]]
                val all = tokens.subList(first.first, last.last + 1).map { it.word }
                val local = all.subList(0, edit.start - first.first) + words + all.subList(edit.end - first.first, all.size)
                Triple(first.start, last.end, local)
            } else {
                val at = tokens.getOrNull(edit.start)?.start ?: text.length
                Triple(at, at, words)
            }
        var after = out.substring(to)
        if (from == 0 && to == 0) after = uncapitalised(after)
        out =
            listOf(out.substring(0, from).trimEnd(), replacement.joinToString(" ", transform = ::engineForm), after.trimStart())
                .filter(String::isNotEmpty)
                .joinToString(" ")
    }
    return if (text.firstOrNull()?.isUpperCase() == true) out.replaceFirstChar(Char::uppercaseChar) else out
}

private fun words(tokens: List<ScoringToken>): List<Word> {
    val out = ArrayList<Word>()
    tokens.forEachIndexed { i, t ->
        val previous = out.lastOrNull()
        if (previous != null && previous.start == t.start) {
            out[out.lastIndex] = Word(previous.start, previous.end, previous.first, i)
        } else {
            out += Word(t.start, t.end, i, i)
        }
    }
    return out
}

private fun engineForm(word: String): String =
    if (word == "i" ||
        word.startsWith("i'")
    ) {
        word.replaceFirstChar(Char::uppercaseChar)
    } else {
        word
    }

private fun uncapitalised(text: String): String {
    val first = text.trimStart().substringBefore(' ')
    return if (first == "I" || first.startsWith("I'")) text else text.replaceFirstChar(Char::lowercaseChar)
}
