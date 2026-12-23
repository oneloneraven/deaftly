package com.oneloneraven.deaftly.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.OpenChats
import com.oneloneraven.deaftly.ui.unfinished.LostChatDialog
import com.oneloneraven.deaftly.ui.unfinished.UnfinishedChatDialog

private val Route.chatScreen: ChatScreenKind?
    get() =
        when (this) {
            is Route.Chat -> if (savedChatId == null) ChatScreenKind.SideBySide else null
            Route.FaceToFace -> ChatScreenKind.FaceToFace
            Route.Transcribe -> ChatScreenKind.Transcribe
            else -> null
        }

private val Route.bringsMessages: Boolean get() = this is Route.Chat && messages.isNotEmpty()

private val ChatScreenKind.route: Route
    get() =
        when (this) {
            ChatScreenKind.SideBySide -> Route.Chat()
            ChatScreenKind.FaceToFace -> Route.FaceToFace
            ChatScreenKind.Transcribe -> Route.Transcribe
        }

/** Keeps to one unfinished chat at a time: opening another waits until the user says what to do with the first. */
internal class UnfinishedChats(
    val chats: OpenChats,
    private val backStack: NavBackStack<NavKey>,
) {
    private var waiting by mutableStateOf<Route?>(null)

    val mustAnswer: Boolean get() = waiting != null || backStack.lastOrNull() == Route.Home

    fun open(route: Route) {
        val unfinished = chats.unfinished.value?.screen
        val opening = route.chatScreen
        when {
            unfinished == null || opening == null -> backStack.add(route)
            opening == unfinished && isOpen(unfinished) && !route.bringsMessages -> carryOn()
            else -> waiting = route
        }
    }

    fun carryOn() {
        waiting = null
        val screen = chats.unfinished.value?.screen ?: return
        val open = backStack.indexOfLast { (it as? Route)?.chatScreen == screen }
        if (open < 0) {
            backStack.closeModule()
            backStack.add(screen.route)
        } else {
            while (backStack.lastIndex > open) backStack.removeLastOrNull()
        }
    }

    fun delete() {
        val next = waiting
        waiting = null
        backStack.closeModule()
        chats.discard()
        next?.let { backStack.add(if (it is Route.Chat) it.asNewVisit() else it) }
    }

    private fun isOpen(screen: ChatScreenKind) = backStack.any { (it as? Route)?.chatScreen == screen }
}

@Composable
internal fun UnfinishedChatPrompt(unfinished: UnfinishedChats) {
    val chat by unfinished.chats.unfinished.collectAsStateWithLifecycle()
    val lost by unfinished.chats.lost.collectAsStateWithLifecycle()
    if (!unfinished.mustAnswer) return
    val current = chat
    when {
        lost -> LostChatDialog(unfinished.chats::acknowledgeLost)
        current != null -> UnfinishedChatDialog(current, unfinished::carryOn, unfinished::delete)
    }
}
