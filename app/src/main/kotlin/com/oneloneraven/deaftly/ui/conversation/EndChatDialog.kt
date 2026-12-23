package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget

@Composable
fun EndChatDialog(
    saveFailed: Boolean,
    onKeep: () -> Unit,
    onDelete: () -> Unit,
    onKeepChatting: () -> Unit,
    wording: EndChatWording = EndChatWording.SideBySide,
    saving: Boolean = false,
) {
    val c = Deaftly.colors
    AlertDialog(
        onDismissRequest = { if (!saving) onKeepChatting() },
        containerColor = c.surface,
        titleContentColor = c.ink,
        textContentColor = c.inkSecondary,
        title = { Text(stringResource(wording.title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space10)) {
                Text(stringResource(R.string.chat_keep_text))
                if (saveFailed) {
                    Text(
                        stringResource(wording.saveFailed),
                        color = c.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
                PrimaryButton(
                    text = stringResource(R.string.chat_keep_confirm),
                    onClick = onKeep,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving,
                )
                TextButton(onClick = onDelete, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget), enabled = !saving) {
                    Text(stringResource(R.string.chat_keep_delete), color = c.error, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onKeepChatting, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget), enabled = !saving) {
                    Text(stringResource(wording.keepGoing), color = c.ink)
                }
            }
        },
        confirmButton = {},
    )
}

@Composable
fun KeepChatDialog(
    save: ChatSave,
    onEnd: () -> Unit,
    onKeepChatting: () -> Unit,
    wording: EndChatWording = EndChatWording.SideBySide,
) {
    val progress by save.progress.collectAsStateWithLifecycle()
    val latestEnd by rememberUpdatedState(onEnd)
    LaunchedEffect(progress) { if (progress == SaveProgress.Saved) latestEnd() }
    EndChatDialog(
        saveFailed = progress == SaveProgress.Failed,
        onKeep = save::start,
        onDelete = onEnd,
        onKeepChatting = {
            save.forgetFailure()
            onKeepChatting()
        },
        wording = wording,
        saving = progress == SaveProgress.Saving || progress == SaveProgress.Saved,
    )
}
