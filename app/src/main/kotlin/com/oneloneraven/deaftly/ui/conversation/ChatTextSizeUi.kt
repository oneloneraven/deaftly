package com.oneloneraven.deaftly.ui.conversation

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.core.settings.ChatTextSize

private const val LINE_HEIGHT_RATIO = 1.4f

@get:StringRes
val ChatTextSize.label: Int
    get() =
        when (this) {
            ChatTextSize.Small -> R.string.chat_text_size_small
            ChatTextSize.Medium -> R.string.chat_text_size_medium
            ChatTextSize.Large -> R.string.chat_text_size_large
            ChatTextSize.ExtraLarge -> R.string.chat_text_size_extra_large
        }

@Composable
fun chatTextStyle(sp: Int): TextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = sp.sp, lineHeight = (sp * LINE_HEIGHT_RATIO).sp)
