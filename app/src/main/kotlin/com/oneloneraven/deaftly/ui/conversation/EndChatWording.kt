package com.oneloneraven.deaftly.ui.conversation

import androidx.annotation.StringRes
import com.oneloneraven.deaftly.R

enum class EndChatWording(
    @param:StringRes val title: Int,
    @param:StringRes val saveFailed: Int,
    @param:StringRes val keepGoing: Int,
) {
    SideBySide(R.string.chat_keep_title, R.string.chat_keep_failed, R.string.chat_end_keep),
    Transcribe(R.string.listen_keep_title, R.string.listen_keep_failed, R.string.listen_end_keep),
}
