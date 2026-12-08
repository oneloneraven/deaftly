package com.oneloneraven.deaftly.ui.settings

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import com.oneloneraven.deaftly.R
import com.oneloneraven.deaftly.ui.icons.DeaftlyIcons
import kotlinx.serialization.Serializable

@Serializable
enum class SettingsSection(
    @param:StringRes val title: Int,
) {
    Templates(R.string.settings_names_heading),
    Chat(R.string.settings_chat_heading),
    Show(R.string.settings_scheme_heading),
    VoiceTyping(R.string.settings_voice_heading),
    Appearance(R.string.settings_appearance_heading),
    ;

    val icon: ImageVector
        get() =
            when (this) {
                Templates -> DeaftlyIcons.Template
                Chat -> DeaftlyIcons.Chat
                Show -> DeaftlyIcons.Expand
                VoiceTyping -> DeaftlyIcons.Mic
                Appearance -> DeaftlyIcons.Contrast
            }
}
