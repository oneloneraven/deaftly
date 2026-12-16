package com.oneloneraven.deaftly.ui.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable

// Supplied by debug builds only, as developerSettingsPage; release builds have none.
interface DeveloperSettingsPage {
    @get:StringRes
    val title: Int

    @Composable
    fun Screen(onBack: () -> Unit)
}
