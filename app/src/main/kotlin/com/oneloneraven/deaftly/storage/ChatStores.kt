package com.oneloneraven.deaftly.storage

import kotlinx.coroutines.CoroutineScope

/** Where a conversation goes while it's open and, if the user keeps it, afterwards. [writeScope] outlives the screen. */
class ChatStores(
    val kept: SavedChatStore,
    val open: OpenChats,
    val writeScope: CoroutineScope,
)
