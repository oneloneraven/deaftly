package com.oneloneraven.deaftly.ui.unfinished

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.storage.ChatScreenKind
import com.oneloneraven.deaftly.storage.StoredChat
import com.oneloneraven.deaftly.ui.components.PrimaryButton
import com.oneloneraven.deaftly.ui.components.spoken
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.theme.TouchTarget
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val ChatScreenKind.label: Int
    @StringRes get() =
        when (this) {
            ChatScreenKind.SideBySide -> R.string.hub_side_by_side
            ChatScreenKind.FaceToFace -> R.string.hub_face_to_face
            ChatScreenKind.Transcribe -> R.string.hub_transcribe
        }

@Composable
fun UnfinishedChatDialog(
    chat: StoredChat,
    onCarryOn: () -> Unit,
    onDelete: () -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    if (confirmingDelete) {
        StackedDialog(
            title = stringResource(R.string.unfinished_delete_title),
            text = stringResource(R.string.unfinished_delete_text),
            onDismiss = { confirmingDelete = false },
        ) {
            PrimaryButton(
                text = stringResource(R.string.unfinished_delete),
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                destructive = true,
            )
            QuietButton(stringResource(R.string.unfinished_delete_cancel), onClick = { confirmingDelete = false })
        }
    } else {
        val message = if (chat.recovered) R.string.unfinished_closed else R.string.unfinished_still_open
        val moment = if (chat.recovered) chat.changedAt else chat.startedAt
        StackedDialog(
            title = stringResource(R.string.unfinished_title),
            text = stringResource(message, stringResource(chat.screen.label), momentText(moment, today)),
        ) {
            PrimaryButton(text = stringResource(R.string.unfinished_carry_on), onClick = onCarryOn, modifier = Modifier.fillMaxWidth())
            QuietButton(stringResource(R.string.unfinished_delete), destructive = true, onClick = { confirmingDelete = true })
        }
    }
}

@Composable
fun LostChatDialog(onDismiss: () -> Unit) {
    StackedDialog(
        title = stringResource(R.string.unfinished_lost_title),
        text = stringResource(R.string.unfinished_lost_text),
        onDismiss = onDismiss,
    ) {
        PrimaryButton(text = stringResource(R.string.unfinished_lost_ok), onClick = onDismiss, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun StackedDialog(
    title: String,
    text: String,
    onDismiss: () -> Unit = {},
    buttons: @Composable () -> Unit,
) {
    val c = Deaftly.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        titleContentColor = c.ink,
        textContentColor = c.inkSecondary,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Deaftly.spacing.space10),
            ) {
                Text(text, modifier = Modifier.spoken(text))
                buttons()
            }
        },
        confirmButton = {},
    )
}

@Composable
private fun QuietButton(
    text: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
) {
    val c = Deaftly.colors
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = TouchTarget)) {
        Text(text, color = if (destructive) c.error else c.ink, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun momentText(
    millis: Long,
    today: LocalDate,
): String {
    val locale = LocalConfiguration.current.locales[0]
    val moment = remember(millis) { Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()) }
    val time = remember(locale, moment) { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(moment) }
    return when (moment.toLocalDate()) {
        today -> {
            stringResource(R.string.unfinished_today, time)
        }

        today.minusDays(1) -> {
            stringResource(R.string.unfinished_yesterday, time)
        }

        else -> {
            val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(moment)
            stringResource(R.string.unfinished_earlier, date, time)
        }
    }
}
