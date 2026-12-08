package com.oneloneraven.deaftly.core.settings

import com.oneloneraven.deaftly.core.chat.ChatProfile
import kotlinx.coroutines.flow.Flow

public interface SettingsRepository {
    public val showScheme: Flow<ShowScheme?>

    public val showTextSize: Flow<ShowTextSize>

    public val chatProfile: Flow<ChatProfile>

    public val firstRunDone: Flow<Boolean>

    public val chatTextSize: Flow<ChatTextSize>

    public val chatSidesSwapped: Flow<Boolean>

    public val transcribeBanner: Flow<TranscribeBanner>

    public val appearance: Flow<AppearanceSettings>

    public val personalNames: Flow<PersonalNames>

    public val voiceTyping: Flow<VoiceTypingSettings>

    public suspend fun setShowScheme(scheme: ShowScheme)

    public suspend fun setShowTextSize(size: ShowTextSize)

    public suspend fun updateChatProfile(change: (ChatProfile) -> ChatProfile)

    public suspend fun setFirstRunDone()

    public suspend fun setChatTextSize(size: ChatTextSize)

    public suspend fun setChatSidesSwapped(swapped: Boolean)

    public suspend fun updateTranscribeBanner(change: (TranscribeBanner) -> TranscribeBanner)

    public suspend fun updateAppearance(change: (AppearanceSettings) -> AppearanceSettings)

    public suspend fun updatePersonalNames(change: (PersonalNames) -> PersonalNames)

    public suspend fun updateVoiceTyping(change: (VoiceTypingSettings) -> VoiceTypingSettings)
}
