package com.oneloneraven.deaftly.core.template

import kotlinx.coroutines.flow.Flow

/** Every change returns false when it couldn't be saved. */
public interface TemplateRepository {
    public val templates: Flow<List<Template>>

    public val pinnedOrder: Flow<List<String>>

    public val hiddenBuiltInCount: Flow<Int>

    public val editedBuiltInCount: Flow<Int>

    public suspend fun add(template: Template): Boolean

    public suspend fun update(template: Template): Boolean

    public suspend fun delete(id: String): Boolean

    public suspend fun duplicate(
        id: String,
        title: String,
    ): Template?

    public suspend fun setPinned(
        id: String,
        pinned: Boolean,
    ): Boolean

    public suspend fun setPinnedOrder(ids: List<String>): Boolean

    public suspend fun setCategory(
        id: String,
        category: String,
    ): Boolean

    public suspend fun restoreBuiltIn(id: String): Boolean

    public suspend fun restoreBuiltIns(includeEdited: Boolean): Boolean
}
