package com.oneloneraven.deaftly.ui.accessibility

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsOwner
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeAccessibilityValidator

object ScreenChecks : ComposeAccessibilityValidator {
    override fun check(view: View) {
        val faults = composeViews(view.rootView).flatMap(::faultsOn)
        if (faults.isNotEmpty()) throw AssertionError(faults.joinToString("\n", prefix = "Accessibility faults on this screen:\n"))
    }

    private fun faultsOn(view: View): List<String> {
        val owner = (view as RootForTest).semanticsOwner
        val drawn = view.width > 0 && view.height > 0
        return controlFaults(owner) + if (drawn) textFaults(owner, view.picture()) else emptyList()
    }

    private fun composeViews(view: View): List<View> =
        when (view) {
            is RootForTest -> listOf(view)
            is ViewGroup -> (0 until view.childCount).flatMap { composeViews(view.getChildAt(it)) }
            else -> emptyList()
        }
}

// Nodes come in drawing order, so a later one over the middle of an earlier one hides it.
internal fun SemanticsOwner.visibleNodes(mergingEnabled: Boolean): List<SemanticsNode> {
    val placed = getAllSemanticsNodes(mergingEnabled).filter { it.layoutInfo.isPlaced }
    return placed.filterIndexed { index, node ->
        val middle = node.boundsInRoot.center
        placed.drop(index + 1).none { middle in it.boundsInRoot && !it.isInside(node) }
    }
}

internal fun SemanticsNode.isInside(other: SemanticsNode): Boolean = generateSequence(parent) { it.parent }.any { it.id == other.id }

internal val SemanticsNode.enabled: Boolean
    get() = generateSequence(this) { it.parent }.none { it.config.getOrNull(SemanticsProperties.Disabled) != null }

internal val SemanticsNode.spokenName: String
    get() =
        config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString()
            ?: config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text }
            ?: config.getOrNull(SemanticsProperties.EditableText)?.text
            ?: ""
