package com.oneloneraven.deaftly.ui.conversation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SaveProgress { NotStarted, Saving, Saved, Failed }

class ChatSave(
    private val writeScope: CoroutineScope,
    private val onSaved: () -> Unit = {},
    private val save: suspend () -> Boolean,
) {
    private val current = MutableStateFlow(SaveProgress.NotStarted)

    val progress: StateFlow<SaveProgress> = current.asStateFlow()

    fun start() {
        if (current.value == SaveProgress.Saving || current.value == SaveProgress.Saved) return
        current.value = SaveProgress.Saving
        writeScope.launch(Dispatchers.Main.immediate) {
            val saved = save()
            if (saved) onSaved()
            current.value = if (saved) SaveProgress.Saved else SaveProgress.Failed
        }
    }

    fun forgetFailure() {
        current.compareAndSet(SaveProgress.Failed, SaveProgress.NotStarted)
    }
}
