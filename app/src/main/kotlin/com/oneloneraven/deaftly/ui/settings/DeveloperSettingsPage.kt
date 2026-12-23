package com.oneloneraven.deaftly.ui.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable

// Debug builds supply this as developerSettingsPage; release builds have none.
interface DeveloperSettingsPage {
    @get:StringRes
    val title: Int

    @Composable
    fun Screen(onBack: () -> Unit)
}
