package com.oneloneraven.deaftly.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.oneloneraven.deaftly.AppContainer
import com.oneloneraven.deaftly.ui.settings.MarkingSettingsScreen
import com.oneloneraven.deaftly.ui.settings.MarkingSettingsViewModel
import com.oneloneraven.deaftly.ui.settings.SettingsScreen
import com.oneloneraven.deaftly.ui.settings.SettingsViewModel

internal fun EntryProviderScope<NavKey>.settingsEntries(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    entry<Route.Settings> {
        val viewModel = viewModel<SettingsViewModel>(factory = container.settingsViewModelFactory)
        SettingsScreen(viewModel, onClose = backStack::closeModule, onOpenMarking = { backStack.add(Route.Marking) })
    }
    entry<Route.Marking> {
        val viewModel = viewModel<MarkingSettingsViewModel>(factory = container.markingSettingsViewModelFactory)
        MarkingSettingsScreen(viewModel, onBack = { backStack.removeLastOrNull() })
    }
}
