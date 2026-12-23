package com.oneloneraven.deaftly.ui.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.core.template.TemplateRepository
import com.oneloneraven.deaftly.ui.decodeSaved
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.util.UUID

private const val DRAFT_KEY = "draft"

enum class EditorPhase { Loading, Missing, Ready }

sealed interface EditorExit {
    data object Saved : EditorExit

    data object Cancelled : EditorExit

    data object Deleted : EditorExit

    data class Copied(
        val templateId: String,
    ) : EditorExit
}

data class EditorUiState(
    val phase: EditorPhase = EditorPhase.Loading,
    val draft: EditorDraft = EditorDraft(),
    val categories: List<String> = emptyList(),
    val names: PersonalNames = PersonalNames(),
    val isNew: Boolean = false,
    val builtIn: Boolean = false,
    val showErrors: Boolean = false,
    val dirty: Boolean = false,
    val exit: EditorExit? = null,
)

class EditorStrings(
    val copyTitle: (String) -> String,
)

class EditorViewModel(
    private val templateId: String?,
    private val repository: TemplateRepository,
    private val savedState: SavedStateHandle,
    private val personalNames: Flow<PersonalNames>,
    private val strings: EditorStrings,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private val current = MutableStateFlow(EditorUiState(isNew = templateId == null))
    val state: StateFlow<EditorUiState> = current.asStateFlow()

    private var baseline: Template? = null
    private var busy = false
    private val createdId by lazy(newId)

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { personalNames.collect { names -> current.update { it.copy(names = names) } } }
    }

    fun edit(change: (EditorDraft) -> EditorDraft) {
        commit(change(current.value.draft))
    }

    fun save() {
        launchGuarded {
            val saved = buildTemplate() ?: return@launchGuarded
            val kept = if (templateId == null) repository.add(saved) else repository.update(saved)
            if (kept) current.update { it.copy(exit = EditorExit.Saved) }
        }
    }

    fun makeCopy() {
        launchGuarded {
            val copyId = newId()
            val copy =
                buildTemplate(copyId)?.copy(
                    title =
                        strings.copyTitle(
                            current.value.draft.name
                                .trim(),
                        ),
                ) ?: return@launchGuarded
            if (repository.add(copy.copy(pinned = false, builtIn = false))) current.update { it.copy(exit = EditorExit.Copied(copyId)) }
        }
    }

    fun delete() {
        val id = templateId ?: return
        launchGuarded {
            if (repository.delete(id)) current.update { it.copy(exit = EditorExit.Deleted) }
        }
    }

    fun restoreOriginal() {
        val id = templateId
        if (id == null || !current.value.builtIn) return
        launchGuarded {
            if (!repository.restoreBuiltIn(id)) return@launchGuarded
            repository.templates
                .first()
                .firstOrNull { it.id == id }
                ?.let {
                    val initial = EditorDraft.from(it)
                    baseline = initial.toTemplate(it.id, it.pinned, it.builtIn)
                    commit(initial)
                }
            current.update { it.copy(showErrors = false) }
        }
    }

    fun discard() = current.update { it.copy(exit = EditorExit.Cancelled) }

    private suspend fun load() {
        val all = repository.templates.first()
        val categories = all.map { it.category }.distinct()
        val existing = templateId?.let { id -> all.firstOrNull { it.id == id } }
        if (templateId != null && existing == null) {
            current.update { it.copy(phase = EditorPhase.Missing) }
            return
        }
        val initial = existing?.let(EditorDraft::from) ?: EditorDraft(category = categories.firstOrNull().orEmpty())
        val id = existing?.id ?: createdId
        baseline = initial.toTemplate(id, existing?.pinned ?: false, existing?.builtIn ?: false)
        val draft = decodeSaved(EditorDraft.serializer(), savedState[DRAFT_KEY]) ?: initial
        current.update {
            it.copy(
                phase = EditorPhase.Ready,
                draft = draft,
                categories = categories,
                builtIn = existing?.builtIn == true,
                dirty = draft.differsFrom(baseline),
            )
        }
    }

    private suspend fun buildTemplate(id: String? = null): Template? {
        val original = baseline
        val draft = current.value.draft
        val categories = current.value.categories
        current.update { it.copy(showErrors = it.showErrors || draft.errors.isNotEmpty()) }
        return if (original == null || draft.errors.isNotEmpty()) {
            null
        } else {
            val target = id ?: original.id
            val latest = if (id == null) repository.templates.first().firstOrNull { it.id == target } else null
            draft
                .copy(
                    category = categories.matching(draft.category),
                ).toTemplate(target, latest?.pinned ?: original.pinned, original.builtIn)
        }
    }

    private fun commit(next: EditorDraft) {
        current.update { it.copy(draft = next, dirty = next.differsFrom(baseline)) }
        savedState[DRAFT_KEY] = Json.encodeToString(EditorDraft.serializer(), next)
    }

    private fun launchGuarded(block: suspend () -> Unit) {
        if (busy || current.value.phase != EditorPhase.Ready) return
        busy = true
        viewModelScope.launch {
            try {
                block()
            } finally {
                busy = false
            }
        }
    }
}

private fun EditorDraft.differsFrom(baseline: Template?): Boolean =
    baseline != null && toTemplate(baseline.id, baseline.pinned, baseline.builtIn) != baseline

private fun List<String>.matching(name: String): String = firstOrNull { it.equals(name.trim(), ignoreCase = true) } ?: name
