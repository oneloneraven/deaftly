package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow

private const val SCROLL_TO_END = 1_000_000f

@Composable
fun FollowNewest(
    list: LazyListState,
    newest: Any,
    returnOn: Any = Unit,
) {
    var following by remember { mutableStateOf(true) }
    LaunchedEffect(list) {
        snapshotFlow { list.isScrollInProgress }.collect { scrolling -> following = !scrolling && !list.canScrollForward }
    }
    LaunchedEffect(returnOn) { following = true }
    LaunchedEffect(newest, returnOn) {
        if (following) list.scrollBy(SCROLL_TO_END)
    }
}
