package com.oneloneraven.deaftly.core.template

import kotlinx.coroutines.flow.Flow

public interface TemplateRepository {
    public val templates: Flow<List<Template>>

    public val pinnedOrder: Flow<List<String>>

    public val hiddenBuiltInCount: Flow<Int>

    public val editedBuiltInCount: Flow<Int>

    public suspend fun add(template: Template)

    public suspend fun update(template: Template)

    public suspend fun delete(id: String)

    public suspend fun duplicate(
        id: String,
        title: String,
    ): Template?

    public suspend fun setPinned(
        id: String,
        pinned: Boolean,
    )

    public suspend fun setPinnedOrder(ids: List<String>)

    public suspend fun setCategory(
        id: String,
        category: String,
    )

    public suspend fun restoreBuiltIn(id: String)

    public suspend fun restoreBuiltIns(includeEdited: Boolean)
}
