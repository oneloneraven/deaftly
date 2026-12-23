package com.oneloneraven.deaftly.ui.storage

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.storage.StorageNotice
import com.oneloneraven.deaftly.storage.StorageNotices
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.components.spoken
import com.oneloneraven.deaftly.ui.theme.Deaftly

private val StorageNotice.message: Int
    @StringRes get() =
        when (this) {
            StorageNotice.TemplateNotSaved -> R.string.storage_template_not_saved
            StorageNotice.ChangeNotSaved -> R.string.storage_change_not_saved
            StorageNotice.StoreDamaged -> R.string.storage_damaged
        }

@Composable
fun StorageNoticePrompt(notices: StorageNotices) {
    val waiting by notices.waiting.collectAsStateWithLifecycle()
    waiting.firstOrNull()?.let { notice -> StorageNoticeDialog(notice, onDismiss = { notices.dismiss(notice) }) }
}

@Composable
fun StorageNoticeDialog(
    notice: StorageNotice,
    onDismiss: () -> Unit,
) {
    val c = Deaftly.colors
    val message = stringResource(notice.message)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        textContentColor = c.ink,
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space20),
            ) {
                Text(message, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.spoken(message))
                PrimaryButton(text = stringResource(R.string.storage_ok), onClick = onDismiss, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {},
    )
}
