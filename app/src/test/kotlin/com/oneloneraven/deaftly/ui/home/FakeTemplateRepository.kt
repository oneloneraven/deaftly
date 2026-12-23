package com.oneloneraven.deaftly.ui.home

import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.core.template.TemplateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FakeTemplateRepository(
    initial: List<Template>,
    private val builtIns: List<Template> = emptyList(),
) : TemplateRepository {
    private val current = MutableStateFlow(initial)

    override val hiddenBuiltInCount: Flow<Int> = current.map { now -> builtIns.count { builtIn -> now.none { it.id == builtIn.id } } }

    override val editedBuiltInCount: Flow<Int> =
        current.map { now -> builtIns.count { builtIn -> now.any { it.id == builtIn.id && it.copy(pinned = builtIn.pinned) != builtIn } } }

    private val order = MutableStateFlow(emptyList<String>())

    override val templates: Flow<List<Template>> = current

    override val pinnedOrder: Flow<List<String>> =
        combine(current, order) { now, placed ->
            val pinned = now.filter { it.pinned }.map { it.id }
            pinned.filterNot { it in placed } + placed.filter { it in pinned }
        }

    val snapshot: List<Template> get() = current.value

    override suspend fun add(template: Template): Boolean {
        current.value += template
        return true
    }

    override suspend fun update(template: Template): Boolean {
        current.value = current.value.changing(template.id) { template }
        return true
    }

    override suspend fun delete(id: String): Boolean {
        current.value = current.value.filterNot { it.id == id }
        return true
    }

    override suspend fun duplicate(
        id: String,
        title: String,
    ): Template? = null

    override suspend fun setPinned(
        id: String,
        pinned: Boolean,
    ): Boolean {
        current.value = current.value.changing(id) { it.copy(pinned = pinned) }
        order.value = if (pinned) order.value - id + id else order.value - id
        return true
    }

    override suspend fun setPinnedOrder(ids: List<String>): Boolean {
        order.value = ids
        return true
    }

    override suspend fun setCategory(
        id: String,
        category: String,
    ): Boolean {
        current.value = current.value.changing(id) { it.copy(category = category) }
        return true
    }

    override suspend fun restoreBuiltIn(id: String): Boolean = true

    override suspend fun restoreBuiltIns(includeEdited: Boolean): Boolean {
        val shipped = builtIns.associateBy { it.id }
        val kept = if (includeEdited) current.value.map { shipped[it.id] ?: it } else current.value
        current.value = kept + builtIns.filter { builtIn -> current.value.none { it.id == builtIn.id } }
        return true
    }
}

private fun List<Template>.changing(
    id: String,
    transform: (Template) -> Template,
): List<Template> = map { if (it.id == id) transform(it) else it }
