package com.oneloneraven.deaftly.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.oneloneraven.deaftly.AppContainer
import com.oneloneraven.deaftly.feedback.FeedbackKind
import com.oneloneraven.deaftly.ocr.OcrOutcome
import com.oneloneraven.deaftly.ui.chat.ChatExit
import com.oneloneraven.deaftly.ui.chat.ChatOpening
import com.oneloneraven.deaftly.ui.chat.ChatScreen
import com.oneloneraven.deaftly.ui.chat.ChatViewModel
import com.oneloneraven.deaftly.ui.editor.EditorExit
import com.oneloneraven.deaftly.ui.editor.EditorScreen
import com.oneloneraven.deaftly.ui.editor.EditorViewModel
import com.oneloneraven.deaftly.ui.facetoface.FaceToFaceScreen
import com.oneloneraven.deaftly.ui.facetoface.FaceToFaceViewModel
import com.oneloneraven.deaftly.ui.feedback.FeedbackScreen
import com.oneloneraven.deaftly.ui.feedback.FeedbackViewModel
import com.oneloneraven.deaftly.ui.fill.FillScreen
import com.oneloneraven.deaftly.ui.fill.FillViewModel
import com.oneloneraven.deaftly.ui.help.HelpPageScreen
import com.oneloneraven.deaftly.ui.help.HelpTopicsScreen
import com.oneloneraven.deaftly.ui.home.HomeViewModel
import com.oneloneraven.deaftly.ui.home.TemplatePickerScreen
import com.oneloneraven.deaftly.ui.home.TemplatesScreen
import com.oneloneraven.deaftly.ui.hub.HubScreen
import com.oneloneraven.deaftly.ui.ocr.OcrScreen
import com.oneloneraven.deaftly.ui.savedchats.SavedChatsScreen
import com.oneloneraven.deaftly.ui.savedchats.SavedChatsViewModel
import com.oneloneraven.deaftly.ui.share.ShareScreen
import com.oneloneraven.deaftly.ui.share.shareChooser
import com.oneloneraven.deaftly.ui.show.ShowActions
import com.oneloneraven.deaftly.ui.show.ShowScreen
import com.oneloneraven.deaftly.ui.show.ShowViewModel
import com.oneloneraven.deaftly.ui.storage.StorageNoticePrompt
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.transcribe.TranscribeScreen
import com.oneloneraven.deaftly.ui.transcribe.TranscribeViewModel
import com.oneloneraven.deaftly.ui.typeshow.TypeShowScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

@Composable
fun AppNavigation(
    container: AppContainer,
    shortcut: Route? = null,
    onShortcutHandled: () -> Unit = {},
) {
    val firstRunDone by produceState<Boolean?>(null) { value = container.settingsRepository.firstRunDone.first() }
    val openChatLoaded by container.openChats.loaded.collectAsStateWithLifecycle()
    when (val done = firstRunDone.takeIf { openChatLoaded }) {
        null -> Box(Modifier.fillMaxSize().background(Deaftly.colors.ground))
        else -> AppNavigationHost(container, if (done) Route.Home else Route.Welcome, shortcut, onShortcutHandled)
    }
    StorageNoticePrompt(container.storageNotices)
}

internal fun NavBackStack<NavKey>.closeModule() {
    while (size > 1) removeLastOrNull()
}

@Composable
private fun OpenShortcut(
    backStack: NavBackStack<NavKey>,
    shortcut: Route?,
    open: (Route) -> Unit,
    onHandled: () -> Unit,
) {
    LaunchedEffect(shortcut) {
        if (shortcut == null) return@LaunchedEffect
        if (backStack.firstOrNull() == Route.Home && backStack.lastOrNull() != shortcut) open(shortcut)
        onHandled()
    }
}

@Composable
private fun AppNavigationHost(
    container: AppContainer,
    start: Route,
    shortcut: Route?,
    onShortcutHandled: () -> Unit,
) {
    val backStack = rememberNavBackStack(start)
    val unfinished = remember(backStack) { UnfinishedChats(container.openChats, backStack) }
    OpenShortcut(backStack, shortcut, unfinished::open, onShortcutHandled)
    val insertIntoChat: (String) -> Unit = { text ->
        while (backStack.size > 1 && backStack.last() !is Route.Chat && backStack.last() !is Route.FaceToFace) backStack.removeLastOrNull()
        val insertions = if (backStack.last() is Route.FaceToFace) container.faceToFaceInsertions else container.chatInsertions
        insertions.offer(text)
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators =
            listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
        entryProvider =
            entryProvider {
                onboardingEntries(container, backStack)
                homeEntry(container, backStack)
                entry<Route.Templates> {
                    val viewModel = viewModel<HomeViewModel>(factory = container.homeViewModelFactory)
                    TemplatesScreen(viewModel, onNavigate = { backStack.add(it) }, onClose = backStack::closeModule)
                }
                templateEntries(container, backStack, insertIntoChat)
                entry<Route.TypeShow> {
                    TypeShowScreen(
                        onShow = { backStack.add(Route.Show(it)) },
                        onClose = backStack::closeModule,
                    )
                }
                entry<Route.Show> { route ->
                    val viewModel = viewModel<ShowViewModel>(factory = container.showViewModelFactory)
                    ShowScreen(
                        text = route.text,
                        highlights = route.highlights,
                        viewModel = viewModel,
                        actions =
                            ShowActions(
                                onClose = backStack::closeModule,
                                onEdit = { backStack.removeLastOrNull() },
                                onContinueAsChat = { unfinished.open(Route.Chat(listOf(StyledText(route.text)))) },
                            ),
                    )
                }
                conversationEntries(container, backStack)
                entry<Route.Ocr> { OcrEntry(it, container, backStack) }
                settingsEntries(container, backStack)
                helpEntries(container, backStack)
                shareEntry(backStack)
            },
    )
    UnfinishedChatPrompt(unfinished)
}

private fun EntryProviderScope<NavKey>.homeEntry(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    entry<Route.Home> {
        LaunchedEffect(Unit) { container.settingsRepository.setFirstRunDone() }
        val savedChats by container.savedChatStore.summaries.collectAsStateWithLifecycle()
        val savedChatsLoaded by container.savedChatStore.loaded.collectAsStateWithLifecycle()
        val welcomeHiddenFlow = remember(container) { container.settingsRepository.appearance.map { it.hubWelcomeHidden } }
        val welcomeHidden by welcomeHiddenFlow.collectAsStateWithLifecycle(initialValue = null)
        val context = LocalContext.current
        val canPin = remember(context) { ShortcutManagerCompat.isRequestPinShortcutSupported(context) }
        HubScreen(
            onNavigate = { backStack.add(it) },
            hasSavedChats = savedChats.isNotEmpty(),
            savedChatsLoaded = savedChatsLoaded && welcomeHidden != null,
            showWelcome = welcomeHidden == false,
            addToHomeScreen = if (canPin) { route -> AppShortcut.forRoute(route)?.requestPin(context) } else null,
        )
    }
}

private fun EntryProviderScope<NavKey>.shareEntry(backStack: NavBackStack<NavKey>) {
    entry<Route.Share> {
        val context = LocalContext.current
        ShareScreen(
            onShare = { context.startActivity(shareChooser(it)) },
            onClose = backStack::closeModule,
        )
    }
}

private fun EntryProviderScope<NavKey>.helpEntries(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    entry<Route.Help> {
        HelpTopicsScreen(
            container.helpRepository,
            onOpen = { backStack.add(Route.HelpPage(it)) },
            onClose = backStack::closeModule,
            onFeedback = { backStack.add(Route.Feedback(it)) },
            onTour = { backStack.add(Route.Tour(fromHelp = true)) },
        )
    }
    entry<Route.Feedback> { route ->
        val viewModel = viewModel<FeedbackViewModel>(factory = container.feedbackViewModelFactory(route.kind, route.message))
        FeedbackScreen(viewModel, container.appVersion, onDone = { backStack.removeLastOrNull() })
    }
    entry<Route.HelpPage> { route ->
        HelpPageScreen(
            route.slug,
            container.helpRepository,
            onOpenTopic = { backStack.add(Route.HelpPage(it)) },
            onReport = { backStack.add(Route.Feedback(FeedbackKind.Issue, it)) },
            onBack = { backStack.removeLastOrNull() },
        )
    }
}

private fun EntryProviderScope<NavKey>.conversationEntries(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    entry<Route.SavedChats> {
        val viewModel = viewModel<SavedChatsViewModel>(factory = container.savedChatsViewModelFactory)
        SavedChatsScreen(
            viewModel,
            onOpen = { backStack.add(Route.Chat(savedChatId = it)) },
            onClose = backStack::closeModule,
        )
    }
    entry<Route.FaceToFace> {
        val viewModel = viewModel<FaceToFaceViewModel>(factory = container.faceToFaceViewModelFactory)
        FaceToFaceScreen(
            viewModel,
            onEnd = { backStack.removeLastOrNull() },
            onContinue = { backStack[backStack.lastIndex] = Route.Chat().asNewVisit() },
            onInsertTemplate = { backStack.add(Route.TemplatePicker) },
        )
    }
    entry<Route.Transcribe> {
        val viewModel = viewModel<TranscribeViewModel>(factory = container.transcribeViewModelFactory)
        TranscribeScreen(
            viewModel,
            onEnd = { backStack.removeLastOrNull() },
            onContinue = { backStack[backStack.lastIndex] = Route.Chat(listening = true).asNewVisit() },
            onOpenTranscribeSettings = { backStack.add(Route.TranscribeSettings) },
        )
    }
    entry<Route.Chat> { route ->
        val viewModel =
            viewModel<ChatViewModel>(
                factory =
                    container.chatViewModelFactory(
                        ChatOpening(
                            route.messages.map { it.toFormatted() },
                            route.savedChatId,
                            route.listening,
                        ),
                    ),
            )
        val reopened = route.savedChatId != null
        ChatScreen(
            viewModel,
            onEnd = { if (reopened) backStack.removeLastOrNull() else backStack.closeModule() },
            onInsertTemplate = { backStack.add(Route.TemplatePicker) },
            exit = if (reopened) ChatExit.Back else ChatExit.End,
            onOpenTranscribeSettings = { backStack.add(Route.TranscribeSettings) },
        )
    }
}

private fun EntryProviderScope<NavKey>.templateEntries(
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
    insertIntoChat: (String) -> Unit,
) {
    entry<Route.Fill> { route ->
        val viewModel = viewModel<FillViewModel>(factory = container.fillViewModelFactory(route.templateId))
        FillScreen(
            templateId = route.templateId,
            viewModel = viewModel,
            onNavigate = { backStack.add(it) },
            onBack = { backStack.removeLastOrNull() },
            onInsert = if (route.forChat) insertIntoChat else null,
        )
    }
    entry<Route.TemplatePicker> {
        val viewModel = viewModel<HomeViewModel>(factory = container.homeViewModelFactory)
        TemplatePickerScreen(
            viewModel = viewModel,
            onFill = { backStack.add(Route.Fill(it, forChat = true)) },
            onInsert = insertIntoChat,
            onBack = { backStack.removeLastOrNull() },
        )
    }
    entry<Route.Editor> { route ->
        val viewModel = viewModel<EditorViewModel>(factory = container.editorViewModelFactory(route.templateId))
        EditorScreen(viewModel) { exit ->
            if (exit is EditorExit.Copied) {
                backStack[backStack.lastIndex] = Route.Editor(exit.templateId)
            } else {
                backStack.removeLastOrNull()
            }
        }
    }
}

@Composable
private fun OcrEntry(
    route: Route.Ocr,
    container: AppContainer,
    backStack: NavBackStack<NavKey>,
) {
    OcrScreen(
        viewModelFactory = container.ocrViewModelFactory(route.templateId, route.placeholderKey),
        onClose = { backStack.removeLastOrNull() },
        onTypeInstead = {
            container.ocrOutcomes.post(OcrOutcome.TypeInstead(route.templateId, route.placeholderKey))
            backStack.removeLastOrNull()
        },
        onAdd = { text ->
            container.ocrOutcomes.post(OcrOutcome.Text(route.templateId, route.placeholderKey, text))
            backStack.removeLastOrNull()
        },
    )
}
