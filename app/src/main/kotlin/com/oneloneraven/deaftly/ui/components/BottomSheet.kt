package com.oneloneraven.deaftly.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget

private val HandleWidth = 40.dp
private val HandleHeight = 5.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeaftlyBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = Deaftly.shapes.sheet,
        containerColor = Deaftly.colors.surface,
        contentColor = Deaftly.colors.ink,
        dragHandle = { SheetHandle() },
    ) {
        SheetBody(title, action = action, content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetHandle(color: Color = Deaftly.colors.lineStrong) {
    Box(modifier = Modifier.widthIn(min = TouchTarget), contentAlignment = Alignment.Center) {
        BottomSheetDefaults.DragHandle(
            width = HandleWidth,
            height = HandleHeight,
            color = color,
        )
    }
}

@Composable
internal fun SheetBody(
    title: String,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    start = Deaftly.spacing.space20,
                    end = Deaftly.spacing.space20,
                    bottom = Deaftly.spacing.space24,
                ),
        verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space14),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            action?.invoke()
        }
        content()
    }
}
