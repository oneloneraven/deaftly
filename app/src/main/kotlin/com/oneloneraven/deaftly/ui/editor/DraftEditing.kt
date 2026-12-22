package com.oneloneraven.deaftly.ui.editor

import androidx.compose.ui.text.input.TextFieldValue
import com.oneloneraven.deaftly.core.template.TemplateEditing
import com.oneloneraven.deaftly.core.template.TemplateParser
import com.oneloneraven.deaftly.core.template.TextEdit

fun EditorDraft.withBody(value: TextFieldValue): EditorDraft {
    val kept = TemplateEditing.keepTokensWhole(body, value.text)
    return copy(
        body = kept?.text ?: value.text,
        selectionStart = kept?.cursor ?: value.selection.start,
        selectionEnd = kept?.cursor ?: value.selection.end,
    ).matchPlaceholdersToBody()
}

fun EditorDraft.startPlaceholder(): EditorDraft = copy(adding = DraftPlaceholder(key = ""), selectedKey = null, keyInput = "")

fun EditorDraft.closePlaceholder(): EditorDraft {
    val pending = adding
    val closed = copy(adding = null, selectedKey = null, keyInput = "")
    if (pending == null || keyError != null) return closed
    val key = keyInput.trim()
    val edit = insertAtCursor(key)
    return closed
        .copy(
            body = edit.text,
            selectionStart = edit.cursor,
            selectionEnd = edit.cursor,
            placeholders = placeholders + pending.copy(key = key),
        ).matchPlaceholdersToBody()
}

fun EditorDraft.insertAtCursor(key: String): TextEdit {
    val tokens = TemplateParser.tokens(body)
    val outsideTokens = { offset: Int -> tokens.firstOrNull { offset > it.start && offset < it.end }?.end ?: offset }
    return TemplateEditing.insertToken(body, outsideTokens(selectionStart), outsideTokens(selectionEnd), key)
}

fun EditorDraft.select(key: String): EditorDraft =
    if (key in TemplateEditing.keys(body)) {
        copy(adding = null, selectedKey = key, keyInput = key).matchPlaceholdersToBody()
    } else {
        this
    }

fun EditorDraft.renameSelected(input: String): EditorDraft {
    val current = selectedKey
    val typed = copy(keyInput = input)
    val candidate = input.trim()
    return if (current == null || typed.keyError != null || candidate == current) typed else typed.renamed(current, candidate)
}

private fun EditorDraft.renamed(
    current: String,
    candidate: String,
): EditorDraft {
    val rename = TemplateEditing.renameKey(body, current, candidate)
    return copy(
        body = rename.text,
        selectionStart = rename.mapOffset(selectionStart),
        selectionEnd = rename.mapOffset(selectionEnd),
        placeholders = placeholders.map { if (it.key == current) it.copy(key = candidate) else it },
        selectedKey = candidate,
    )
}

fun EditorDraft.updateSelected(transform: (DraftPlaceholder) -> DraftPlaceholder): EditorDraft =
    if (adding != null) {
        copy(adding = transform(adding))
    } else {
        copy(placeholders = placeholders.map { if (it.key == selectedKey) transform(it) else it })
    }

fun EditorDraft.deleteSelected(): EditorDraft {
    val current = selectedKey ?: return this
    val text = TemplateEditing.removeKey(body, current)
    return copy(
        body = text,
        selectionStart = selectionStart.coerceAtMost(text.length),
        selectionEnd = selectionEnd.coerceAtMost(text.length),
        placeholders = placeholders.filterNot { it.key == current },
        selectedKey = null,
        keyInput = "",
    )
}

private fun EditorDraft.matchPlaceholdersToBody(): EditorDraft {
    val defined = placeholders.associateBy { it.key }
    val kept = placeholders.filter { it.key in TemplateEditing.keys(body) }
    val typed = (TemplateEditing.keys(body) - defined.keys).map { DraftPlaceholder(it) }
    return copy(placeholders = kept + typed)
}
