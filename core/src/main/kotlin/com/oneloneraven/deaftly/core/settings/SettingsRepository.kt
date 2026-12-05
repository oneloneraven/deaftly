package com.oneloneraven.deaftly.core.settings

import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import kotlinx.coroutines.flow.Flow

public interface SettingsRepository {
    public val showScheme: Flow<ShowScheme?>

    public val showTextSize: Flow<ShowTextSize>

    public val chatProfile: Flow<ChatProfile>

    public val firstRunDone: Flow<Boolean>

    public val chatTextSize: Flow<ChatTextSize>

    public val chatSidesSwapped: Flow<Boolean>

    public val listenSignFacesThem: Flow<Boolean>

    public val themeMode: Flow<ThemeMode>

    public val personalNames: Flow<PersonalNames>

    public val markingLevel: Flow<MarkingLevel>

    public suspend fun setShowScheme(scheme: ShowScheme)

    public suspend fun setShowTextSize(size: ShowTextSize)

    public suspend fun setChatProfile(profile: ChatProfile)

    public suspend fun setFirstRunDone()

    public suspend fun setChatTextSize(size: ChatTextSize)

    public suspend fun setChatSidesSwapped(swapped: Boolean)

    public suspend fun setListenSignFacesThem(facesThem: Boolean)

    public suspend fun setThemeMode(mode: ThemeMode)

    public suspend fun updatePersonalNames(change: (PersonalNames) -> PersonalNames)

    public suspend fun setMarkingLevel(level: MarkingLevel)
}
