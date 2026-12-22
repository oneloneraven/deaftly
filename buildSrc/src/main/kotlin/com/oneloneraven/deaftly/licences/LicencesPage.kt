package com.oneloneraven.deaftly.licences

const val LICENCES_PAGE_PATH = "help/licences.md"
private const val REPOSITORY = "https://github.com/oneloneraven/deaftly/blob/main"
private const val INTRODUCTION =
    "Deaftly is released under the One Lone Raven Noncommercial Licence. " +
        "It also includes software, models, fonts and word lists made by other people, each under its own licence. " +
        "This page has all of them."
private const val SCHEDULE = "LICENSE-SCHEDULE.md"
private const val TITLE_PREFIX = "title: "
private val MARKDOWN_SYNTAX = Regex("""[\\`*_\[\]<>]""")
private val BLOCK_START = Regex("""^([-+#]|\d+[.)])""")
private val LIST_ITEM = Regex("""^\s*([-*•]|\(?\d+[.)]|\([a-z]\)|\([ivx]+\))\s+.*""")
private val COPYRIGHT_LINE = Regex("""^Copyright (\([cC]\)|\d)""")
private val RULE = Regex("""^\s*[-=]{4,}\s*$""")
private val RELATIVE_LINK = Regex("""\[([^]]*)]\(#[^)]*\)""")

class LicenceText(
    file: String,
    content: String,
) {
    val title: String =
        content
            .lineSequence()
            .first()
            .also {
                require(
                    it.startsWith(TITLE_PREFIX),
                ) { "licences/texts/$file doesn't start with a title line" }
            }.removePrefix(TITLE_PREFIX)
            .trim()
    val body: String = content.substringAfter('\n').trim('\n')
}

/** The Licences help page: Deaftly's own licence, everything else the app ships, then each licence and notice in full. */
fun licencesPage(
    components: List<LicensedComponent>,
    texts: Map<String, LicenceText>,
    ownLicence: String,
): String {
    val sorted = components.sortedBy { it.name.lowercase() }
    val licences = sorted.map { "${it.licence}.txt" }.distinct()
    val notices = sorted.flatMap { it.notices }.distinct() - licences.toSet()
    val list =
        sorted.joinToString("\n") { component ->
            val titles = (listOf("${component.licence}.txt") + component.notices).map { texts.getValue(it).title }
            "- [${component.name}](${component.source}): ${titles.joinToString("; ")}"
        }
    val full =
        (licences + notices).map { texts.getValue(it) }.joinToString("\n\n") { "### ${it.title}\n\n${plainTextAsMarkdown(it.body)}" }
    return "---\ntitle: Licences\norder: 11\n---\n\n# Licences\n\n" +
        "$INTRODUCTION\n\n" +
        "## Deaftly's licence\n\n${ownLicenceSection(ownLicence)}\n\n" +
        "## Everything else in the app\n\n$list\n\n" +
        "## Licences and notices in full\n\n$full\n"
}

private fun ownLicenceSection(licence: String): String =
    licence
        .trim()
        .lines()
        .joinToString("\n") { line ->
            when {
                line.startsWith("# ") -> "**${line.removePrefix("# ")}**"
                line.startsWith("## ") -> "#$line"
                else -> line.replace(RELATIVE_LINK, "$1").replace("`$SCHEDULE`", "[$SCHEDULE]($REPOSITORY/$SCHEDULE)")
            }
        }

/** Rejoins hard-wrapped lines into paragraphs, so the text fits any screen, and escapes anything Markdown would act on. */
fun plainTextAsMarkdown(text: String): String {
    val paragraphs = mutableListOf<StringBuilder>()
    var startNew = true
    text.lines().forEach { line ->
        val words = line.trim()
        when {
            words.isEmpty() || RULE.matches(line) -> {
                startNew = true
            }

            startNew || LIST_ITEM.matches(line) || COPYRIGHT_LINE.containsMatchIn(words) || endsHeading(paragraphs.last(), words) -> {
                paragraphs += StringBuilder(words)
                startNew = false
            }

            else -> {
                paragraphs.last().append(' ').append(words)
            }
        }
    }
    return paragraphs.joinToString("\n\n") { escapeMarkdown(it.toString()) }
}

/** Licences set their headings in capitals, straight above the text. */
private fun endsHeading(
    paragraph: CharSequence,
    nextLine: String,
) = paragraph.none { it.isLowerCase() } && nextLine.any { it.isLowerCase() }

private fun escapeMarkdown(text: String): String =
    text.replace(MARKDOWN_SYNTAX) { "\\${it.value}" }.replace(BLOCK_START) { it.value.dropLast(1) + "\\" + it.value.last() }
