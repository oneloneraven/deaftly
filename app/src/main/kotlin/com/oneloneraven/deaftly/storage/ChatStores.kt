package com.oneloneraven.deaftly.storage

import kotlinx.coroutines.CoroutineScope

class ChatStores(
    val kept: SavedChatStore,
    val open: OpenChats,
    val writeScope: CoroutineScope,
)
