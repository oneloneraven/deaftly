package com.oneloneraven.deaftly.ui.chat

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

@Composable
internal fun StayAtEndWhenShrunk(
    listState: LazyListState,
    lastItem: Int,
) {
    val latestLastItem by rememberUpdatedState(lastItem)
    LaunchedEffect(listState) {
        var height = 0
        var atEnd = true
        snapshotFlow { listState.layoutInfo.viewportSize.height to listState.canScrollForward }
            .collect { (newHeight, canScrollForward) ->
                if (newHeight < height && atEnd && latestLastItem >= 0) {
                    listState.scrollToEnd(latestLastItem)
                } else {
                    atEnd = !canScrollForward
                }
                height = newHeight
            }
    }
}

private suspend fun LazyListState.scrollToEnd(lastItem: Int) {
    scrollToItem(lastItem)
    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull() ?: return
    val hidden = last.offset + last.size - (info.viewportEndOffset - info.afterContentPadding)
    if (hidden > 0) scrollBy(hidden.toFloat())
}
