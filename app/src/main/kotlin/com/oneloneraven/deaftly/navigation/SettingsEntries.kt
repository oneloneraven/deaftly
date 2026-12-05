package com.oneloneraven.deaftly.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.oneloneraven.deaftly.AppContainer
import com.oneloneraven.deaftly.ui.settings.SettingsScreen
import com.oneloneraven.deaftly.ui.settings.SettingsViewModel
import com.oneloneraven.deaftly.ui.settings.VoiceTypingSettingsScreen
import com.oneloneraven.deaftly.ui.settings.VoiceTypingSettingsViewModel

internal fun EntryProviderScope<NavKey>.settingsEntries(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    entry<Route.Settings> {
        val viewModel = viewModel<SettingsViewModel>(factory = container.settingsViewModelFactory)
        SettingsScreen(viewModel, onClose = backStack::closeModule, onOpenVoiceTyping = { backStack.add(Route.VoiceTyping) })
    }
    entry<Route.VoiceTyping> {
        val viewModel = viewModel<VoiceTypingSettingsViewModel>(factory = container.voiceTypingSettingsViewModelFactory)
        VoiceTypingSettingsScreen(viewModel, onBack = { backStack.removeLastOrNull() })
    }
}
