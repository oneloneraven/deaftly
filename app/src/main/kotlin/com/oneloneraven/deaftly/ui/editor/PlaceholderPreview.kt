package com.oneloneraven.deaftly.ui.editor

import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.core.template.PlaceholderToken
import com.oneloneraven.deaftly.core.template.RenderedPart
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.core.template.TemplateEditing
import com.oneloneraven.deaftly.core.template.TemplateFill
import com.oneloneraven.deaftly.core.template.TemplateParser
import com.oneloneraven.deaftly.core.template.TemplateRenderer

private const val SENTENCE_ENDS = ".!?"
private const val PREVIEW_VALUES = 2
private const val NEW_KEY = "value"

data class PreviewExample(
    val sentence: String,
    val values: List<String>,
)

data class PreviewExamples(
    val type: PreviewExample,
    val list: PreviewExample,
    val scan: PreviewExample,
    val nameSentence: String,
    val names: List<PersonalNames>,
)

fun placeholderPreview(
    draft: EditorDraft,
    names: PersonalNames,
    examples: PreviewExamples,
): List<RenderedPart> {
    val placeholder = draft.selected ?: return emptyList()
    return when (placeholder.fillMethod) {
        FillMethod.Type -> {
            renderExample(placeholder, examples.type)
        }

        FillMethod.Scan -> {
            renderExample(placeholder, examples.scan)
        }

        FillMethod.PickFromList -> {
            val choices = placeholder.toPlaceholder().options.take(PREVIEW_VALUES)
            if (choices.isEmpty()) {
                renderExample(
                    placeholder,
                    examples.list,
                )
            } else {
                draft.inOwnSentence(placeholder, examples.list.copy(values = choices))
            }
        }

        FillMethod.MyName -> {
            val field = placeholder.fillsWith ?: PersonalField.FullName
            val shown = (listOf(names) + examples.names).mapNotNull { it.valueOf(field) }.take(PREVIEW_VALUES)
            draft.inOwnSentence(placeholder, PreviewExample(examples.nameSentence, shown))
        }
    }
}

private fun EditorDraft.inOwnSentence(
    placeholder: DraftPlaceholder,
    example: PreviewExample,
): List<RenderedPart> {
    val key = selectedKey ?: TemplateEditing.nextFreeKey(NEW_KEY, TemplateEditing.keys(body))
    val text = if (selectedKey == null) insertAtCursor(key).text else body
    val sentence = sentenceAround(text, key) ?: return renderExample(placeholder, example)
    return renderExample(placeholder, example.copy(sentence = sentence), key)
}

private fun renderExample(
    placeholder: DraftPlaceholder,
    example: PreviewExample,
    key: String = NEW_KEY,
): List<RenderedPart> {
    val template =
        Template(
            id = "",
            title = "",
            category = "",
            body = example.sentence,
            placeholders = mapOf(key to placeholder.copy(key = key).toPlaceholder()),
        )
    val fill = example.values.fold(TemplateFill()) { fill, value -> fill.add(key, value) }
    return TemplateRenderer.render(template, fill).parts
}

private fun sentenceAround(
    text: String,
    key: String,
): String? {
    val tokens = TemplateParser.tokens(text)
    val token = tokens.firstOrNull { it.key == key } ?: return null
    val breaks = text.indices.filter { text.endsSentence(it) && !tokens.covers(it) }
    val start = breaks.lastOrNull { it < token.start }?.let { it + 1 } ?: 0
    val end = breaks.firstOrNull { it >= token.end }?.let { it + 1 } ?: text.length
    val around = text.substring(start, token.start) + text.substring(token.end, end)
    return text.substring(start, end).trim().takeIf { around.any(Char::isLetter) }
}

private fun String.endsSentence(index: Int): Boolean =
    this[index] == '\n' || (this[index] in SENTENCE_ENDS && getOrNull(index + 1)?.isWhitespace() != false)

private fun List<PlaceholderToken>.covers(index: Int): Boolean = any { index >= it.start && index < it.end }
