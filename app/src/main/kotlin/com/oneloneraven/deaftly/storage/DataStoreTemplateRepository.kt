package com.oneloneraven.deaftly.storage

import androidx.datastore.core.DataStore
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.core.template.TemplateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import java.util.UUID

class DataStoreTemplateRepository(
    private val store: DataStore<StoreDocument>,
    private val builtIns: () -> List<Template>,
    private val notices: StorageNotices = StorageNotices(),
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : TemplateRepository {
    init {
        require(builtIns().all { it.builtIn }) { "Built-in templates must be marked built-in" }
    }

    private val templateChanges =
        store
            .readable { StoreDocument.seeded(builtIns()) }
            .distinctUntilChangedBy { Triple(it.templates, it.pinnedOrder, it.builtInsReceived) }

    override val templates: Flow<List<Template>> = templateChanges.map { document -> document.templates.map(TemplateDto::toDomain) }

    override val pinnedOrder: Flow<List<String>> = templateChanges.map(StoreDocument::effectivePinnedOrder)

    override val hiddenBuiltInCount: Flow<Int> = templateChanges.map { document -> document.hiddenBuiltIns(builtIns()).size }

    override val editedBuiltInCount: Flow<Int> = templateChanges.map { document -> document.editedBuiltIns(builtIns()).size }

    override suspend fun add(template: Template): Boolean =
        store.editTemplates(notices, StorageNotice.TemplateNotSaved) { current ->
            require(current.none { it.id == template.id }) { "A template with this id already exists" }
            current + template.copy(builtIn = false)
        }

    override suspend fun update(template: Template): Boolean =
        store.editTemplates(notices, StorageNotice.TemplateNotSaved) { current ->
            current.replacing(template.id) { existing -> template.copy(builtIn = existing.builtIn) }
        }

    override suspend fun delete(id: String): Boolean =
        store.save(notices) { document ->
            document.copy(templates = document.templates.filterNot { it.id == id }, pinnedOrder = document.pinnedOrder - id)
        }

    override suspend fun duplicate(
        id: String,
        title: String,
    ): Template? {
        var copy: Template? = null
        val saved =
            store.editTemplates(notices) { current ->
                val source = current.firstOrNull { it.id == id } ?: return@editTemplates current
                val created = source.copy(id = newId(), title = title, pinned = false, builtIn = false)
                copy = created
                current + created
            }
        return copy.takeIf { saved }
    }

    override suspend fun setPinned(
        id: String,
        pinned: Boolean,
    ): Boolean =
        store.save(notices) { document ->
            val rest = document.pinnedOrder - id
            document.copy(
                templates = document.templates.map { if (it.id == id) it.copy(pinned = pinned) else it },
                pinnedOrder = if (pinned) rest + id else rest,
            )
        }

    override suspend fun setPinnedOrder(ids: List<String>): Boolean = store.save(notices) { document -> document.copy(pinnedOrder = ids) }

    override suspend fun setCategory(
        id: String,
        category: String,
    ): Boolean = store.editTemplates(notices) { current -> current.replacing(id) { it.copy(category = category) } }

    override suspend fun restoreBuiltIn(id: String): Boolean {
        val default = builtIns().firstOrNull { it.id == id } ?: return true
        return store.save(notices) { document -> document.restoring(listOf(default)) }
    }

    override suspend fun restoreBuiltIns(includeEdited: Boolean): Boolean =
        store.save(notices) { document ->
            val shipped = builtIns()
            val chosen = (document.hiddenBuiltIns(shipped) + if (includeEdited) document.editedBuiltIns(shipped) else emptyList()).toSet()
            document.restoring(shipped.filter { it.id in chosen })
        }
}

// Pinned templates with no recorded place, such as built-ins that arrive pinned, come before the ones the user placed.
private fun StoreDocument.effectivePinnedOrder(): List<String> {
    val pinned = templates.filter { it.pinned }.map { it.id }
    return pinned.filterNot { it in pinnedOrder } + pinnedOrder.filter { it in pinned }
}

private fun List<Template>.replacing(
    id: String,
    change: (Template) -> Template,
): List<Template> = map { if (it.id == id) change(it) else it }

private suspend fun DataStore<StoreDocument>.editTemplates(
    notices: StorageNotices,
    notice: StorageNotice = StorageNotice.ChangeNotSaved,
    change: (List<Template>) -> List<Template>,
): Boolean =
    save(notices, notice) { document ->
        document.copy(templates = change(document.templates.map(TemplateDto::toDomain)).map(Template::toDto))
    }
