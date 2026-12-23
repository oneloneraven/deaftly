package com.oneloneraven.deaftly.ui.home

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
internal fun LazyItemScope.PinnedCard(
    template: HomeTemplate,
    position: PinPosition,
    drag: PinnedDrag,
    actions: HomeActions,
    onOpenOptions: ((String) -> Unit)?,
) {
    val haptics = LocalHapticFeedback.current
    ReorderableItem(drag.reorder, key = template.id, enabled = onOpenOptions != null) { dragging ->
        val elevation by animateDpAsState(if (dragging) DragElevation else 0.dp, label = "dragElevation")
        val handle =
            Modifier.draggableHandle(
                onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
                onDragStopped = {
                    actions.onMovePinned(template.id, drag.indexOf(template.id))
                    haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
                },
            )
        TemplateCard(
            template = template,
            actions = actions,
            onOpenOptions = onOpenOptions,
            position = position,
            modifier = Modifier.shadow(elevation, Deaftly.shapes.cardSmall),
            handle = onOpenOptions?.let { { DragHandle(handle) } },
        )
    }
}

@Composable
private fun DragHandle(modifier: Modifier) {
    // Runs the touch target into the card's end padding, so the dots sit near the edge without a smaller target.
    Box(
        modifier = Modifier.offset(x = Deaftly.spacing.space16).then(modifier).size(TouchTarget),
        contentAlignment = Alignment.Center,
    ) {
        Icon(DeaftlyIcons.DragHandle, contentDescription = null, tint = Deaftly.colors.inkMuted)
    }
}

// Holds the order while a drag is in flight, so the list moves under the finger before the store catches up.
@Stable
internal class PinnedDrag(
    private val orderState: State<List<HomeTemplate>>,
    val reorder: ReorderableLazyListState,
) {
    val order: List<HomeTemplate> get() = orderState.value

    fun indexOf(id: String): Int = order.indexOfFirst { it.id == id }
}

@Composable
internal fun rememberPinnedDrag(
    pinned: List<HomeTemplate>,
    listState: LazyListState,
): PinnedDrag {
    val haptics = LocalHapticFeedback.current
    val order = remember(pinned) { mutableStateOf(pinned) }
    val reorder =
        rememberReorderableLazyListState(listState) { from, to ->
            val current = order.value
            val fromIndex = current.indexOfFirst { it.id == from.key }
            val toIndex = current.indexOfFirst { it.id == to.key }
            if (fromIndex >= 0 && toIndex >= 0) {
                order.value = current.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            }
        }
    return remember(order, reorder) { PinnedDrag(order, reorder) }
}

private val DragElevation = 8.dp
