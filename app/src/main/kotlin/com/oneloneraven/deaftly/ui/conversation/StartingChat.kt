package com.oneloneraven.deaftly.ui.conversation

import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.Conversation
import com.oneloneraven.deaftly.core.chat.FormattedText
import com.oneloneraven.deaftly.core.chat.ParticipantId
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.core.settings.withChatName
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

internal suspend fun SettingsRepository.startingProfile(): ChatProfile = chatProfile.first().withChatName(personalNames.first())

internal fun Conversation.startedWith(
    messages: List<FormattedText> = emptyList(),
    heard: List<Heard> = emptyList(),
): Conversation {
    val sent = messages.map { it.trimmed() }.filterNot { it.isBlank }
    val said = heard.filter { it.text.isNotBlank() }
    if (sent.isEmpty() && said.isEmpty()) return this
    val withSent = sent.fold(this) { chat, text -> chat.append(text.spans) }
    return said.fold(withSent.withTurn(ParticipantId.B)) { chat, next -> chat.appendTranscribed(next.text, next.marks) }
}
