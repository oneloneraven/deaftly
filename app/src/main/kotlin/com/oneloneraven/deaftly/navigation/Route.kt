package com.oneloneraven.deaftly.navigation

import androidx.navigation3.runtime.NavKey
import com.oneloneraven.deaftly.feedback.FeedbackKind
import com.oneloneraven.deaftly.ui.settings.SettingsSection
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Home : Route

    @Serializable
    data object Templates : Route

    @Serializable
    data class Fill(
        val templateId: String,
        val forChat: Boolean = false,
    ) : Route

    @Serializable
    data object TemplatePicker : Route

    @Serializable
    data class Show(
        val text: String = "",
        val highlights: List<HighlightRange> = emptyList(),
    ) : Route

    @Serializable
    data object TypeShow : Route

    @Serializable
    data class Chat(
        val messages: List<StyledText> = emptyList(),
        val savedChatId: String? = null,
        val listening: Boolean = false,
        val visit: String? = null,
    ) : Route {
        // Equal routes share a view model, so a chat that must not pick up another's needs a route of its own.
        fun asNewVisit() = copy(visit = UUID.randomUUID().toString())
    }

    @Serializable
    data object FaceToFace : Route

    @Serializable
    data object Transcribe : Route

    @Serializable
    data class Ocr(
        val templateId: String,
        val placeholderKey: String,
    ) : Route

    @Serializable
    data class Editor(
        val templateId: String? = null,
    ) : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data class SettingsPage(
        val section: SettingsSection,
    ) : Route

    @Serializable
    data object TranscribeSettings : Route

    @Serializable
    data object DeveloperSettings : Route

    @Serializable
    data object SavedChats : Route

    @Serializable
    data object Help : Route

    @Serializable
    data class HelpPage(
        val slug: String,
    ) : Route

    @Serializable
    data object Share : Route

    @Serializable
    data class Feedback(
        val kind: FeedbackKind,
        val message: String = "",
    ) : Route

    @Serializable
    data object Welcome : Route

    @Serializable
    data object Setup : Route

    @Serializable
    data object AllSet : Route

    @Serializable
    data class Tour(
        val fromHelp: Boolean = false,
    ) : Route
}

@Serializable
data class HighlightRange(
    val start: Int,
    val end: Int,
)
