package com.oneloneraven.deaftly.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.oneloneraven.deaftly.AppContainer
import com.oneloneraven.deaftly.ui.onboarding.AllSetScreen
import com.oneloneraven.deaftly.ui.onboarding.SetupScreen
import com.oneloneraven.deaftly.ui.onboarding.SetupViewModel
import com.oneloneraven.deaftly.ui.onboarding.TourScreen
import com.oneloneraven.deaftly.ui.onboarding.WelcomeScreen

internal fun EntryProviderScope<NavKey>.onboardingEntries(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    entry<Route.Welcome> {
        WelcomeScreen(onGetStarted = { backStack.add(Route.Tour()) }, onSkip = { backStack.add(Route.Setup) })
    }
    entry<Route.Tour> { route ->
        TourScreen(
            fromHelp = route.fromHelp,
            onLeave = { if (route.fromHelp) backStack.removeLastOrNull() else backStack.add(Route.Setup) },
        )
    }
    entry<Route.Setup> {
        val viewModel = viewModel<SetupViewModel>(factory = container.setupViewModelFactory)
        SetupScreen(viewModel, onLeave = { backStack.add(Route.AllSet) })
    }
    entry<Route.AllSet> {
        AllSetScreen(onStart = {
            backStack.add(Route.Home)
            while (backStack.size > 1) backStack.removeAt(0)
        })
    }
}
