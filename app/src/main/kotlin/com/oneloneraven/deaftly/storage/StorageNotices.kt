package com.oneloneraven.deaftly.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class StorageNotice { TemplateNotSaved, ChangeNotSaved, StoreDamaged }

class StorageNotices {
    private val current = MutableStateFlow(emptyList<StorageNotice>())

    val waiting: StateFlow<List<StorageNotice>> = current.asStateFlow()

    fun report(notice: StorageNotice) = current.update { if (notice in it) it else it + notice }

    fun dismiss(notice: StorageNotice) = current.update { it - notice }
}
