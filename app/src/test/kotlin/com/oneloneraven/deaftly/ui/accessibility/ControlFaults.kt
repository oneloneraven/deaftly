package com.oneloneraven.deaftly.ui.accessibility

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val MinimumTarget = 48.dp
private val SmallestTarget = 24.dp

internal fun controlFaults(owner: SemanticsOwner): List<String> {
    val controls = owner.visibleNodes(mergingEnabled = true).filter { it.isControl && it.enabled }
    return controls.flatMap { listOfNotNull(namelessFault(it), squashedFault(it), crowdedFault(it, controls)) }
}

private fun namelessFault(control: SemanticsNode): String? =
    if (control.spokenName.isBlank()) "A control at ${control.boundsInRoot} has nothing for a screen reader to say" else null

private fun squashedFault(control: SemanticsNode): String? =
    if (control.isSmallerThan(SmallestTarget)) {
        "\"${control.spokenName}\" is ${control.size}, and no side can be under $SmallestTarget"
    } else {
        null
    }

private fun crowdedFault(
    control: SemanticsNode,
    controls: List<SemanticsNode>,
): String? {
    if (!control.isSmallerThan(MinimumTarget)) return null
    val intruder = controls.firstOrNull { it.isSeparateFrom(control) && it.boundsInRoot.covers(control.touchBoundsInRoot) }
    return intruder?.let { "\"${control.spokenName}\" is smaller than $MinimumTarget and \"${it.spokenName}\" is too close to it" }
}

// A link inside text is named by its words, which Compose leaves out of the link's own node.
private val SemanticsNode.isControl: Boolean
    get() = config.getOrNull(SemanticsActions.OnClick) != null && config.getOrNull(SemanticsProperties.LinkTestMarker) == null

private fun SemanticsNode.isSmallerThan(target: Dp): Boolean {
    val minimum = with(layoutInfo.density) { target.roundToPx() }
    val scrolledPartlyAway = boundsInRoot.width + 1 < size.width || boundsInRoot.height + 1 < size.height
    return !scrolledPartlyAway && (size.width < minimum || size.height < minimum)
}

private fun SemanticsNode.isSeparateFrom(other: SemanticsNode): Boolean = id != other.id && !isInside(other) && !other.isInside(this)

private fun Rect.covers(area: Rect): Boolean = !isEmpty && intersect(area).let { it.width >= 1 && it.height >= 1 }
