package com.oneloneraven.deaftly.core.settings

import com.oneloneraven.deaftly.core.chat.ChatProfile
import kotlinx.coroutines.flow.Flow

/** Every change returns false when it couldn't be saved. */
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

    public val transcribeSettings: Flow<TranscribeSettings>

    public suspend fun setShowScheme(scheme: ShowScheme): Boolean

    public suspend fun setShowTextSize(size: ShowTextSize): Boolean

    public suspend fun updateChatProfile(change: (ChatProfile) -> ChatProfile): Boolean

    public suspend fun setFirstRunDone(): Boolean

    public suspend fun setChatTextSize(size: ChatTextSize): Boolean

    public suspend fun updateChatSidesSwapped(change: (Boolean) -> Boolean): Boolean

    public suspend fun updateTranscribeBanner(change: (TranscribeBanner) -> TranscribeBanner): Boolean

    public suspend fun updateAppearance(change: (AppearanceSettings) -> AppearanceSettings): Boolean

    public suspend fun updatePersonalNames(change: (PersonalNames) -> PersonalNames): Boolean

    public suspend fun updateTranscribeSettings(change: (TranscribeSettings) -> TranscribeSettings): Boolean
}
