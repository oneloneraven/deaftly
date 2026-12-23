package com.oneloneraven.deaftly.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.oneloneraven.deaftly.AppContainer
import com.oneloneraven.deaftly.developer.developerSettingsPage
import com.oneloneraven.deaftly.ui.settings.SettingsPageScreen
import com.oneloneraven.deaftly.ui.settings.SettingsScreen
import com.oneloneraven.deaftly.ui.settings.SettingsSection
import com.oneloneraven.deaftly.ui.settings.SettingsViewModel
import com.oneloneraven.deaftly.ui.settings.TranscribeSettingsScreen
import com.oneloneraven.deaftly.ui.settings.TranscribeSettingsViewModel

internal fun EntryProviderScope<NavKey>.settingsEntries(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    entry<Route.Settings> {
        SettingsScreen(
            version = container.appVersion,
            onClose = backStack::closeModule,
            onOpen = { backStack.add(it.route()) },
            developer = developerSettingsPage,
            onOpenDeveloper = { backStack.add(Route.DeveloperSettings) },
        )
    }
    entry<Route.SettingsPage> { page ->
        val viewModel = viewModel<SettingsViewModel>(factory = container.settingsViewModelFactory)
        SettingsPageScreen(page.section, viewModel, onBack = { backStack.removeLastOrNull() })
    }
    entry<Route.TranscribeSettings> {
        val viewModel = viewModel<TranscribeSettingsViewModel>(factory = container.transcribeSettingsViewModelFactory)
        TranscribeSettingsScreen(viewModel, onBack = { backStack.removeLastOrNull() })
    }
    entry<Route.DeveloperSettings> {
        developerSettingsPage?.Screen(onBack = { backStack.removeLastOrNull() })
    }
}

private fun SettingsSection.route(): Route = if (this == SettingsSection.Transcribe) Route.TranscribeSettings else Route.SettingsPage(this)
