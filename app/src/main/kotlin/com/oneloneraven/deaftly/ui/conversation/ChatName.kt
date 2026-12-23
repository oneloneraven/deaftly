package com.oneloneraven.deaftly.ui.conversation

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.components.LabelledTextField
import com.oneloneraven.deaftly.ui.theme.Deaftly
import java.text.BreakIterator

const val PARTICIPANT_NAME_MAX_LENGTH = 12

fun limitChatName(name: String): String {
    val characters = BreakIterator.getCharacterInstance().apply { setText(name) }
    var end = 0
    repeat(PARTICIPANT_NAME_MAX_LENGTH) {
        val next = characters.next()
        if (next == BreakIterator.DONE) return name
        end = next
    }
    return name.substring(0, end)
}

@Composable
internal fun ChatNameLabel() {
    Text(
        text = stringResource(R.string.participants_name_label),
        style = MaterialTheme.typography.titleSmall,
        color = Deaftly.colors.ink,
    )
}

@Composable
internal fun ChatNameField(
    value: String,
    placeholder: String,
    hint: String,
    onValueChange: (String) -> Unit,
) {
    val label = stringResource(R.string.participants_name_label)
    LabelledTextField(
        value = value,
        label = null,
        supporting = hint,
        placeholder = placeholder,
        onValueChange = onValueChange,
        modifier = Modifier.semantics { contentDescription = label },
    )
}
