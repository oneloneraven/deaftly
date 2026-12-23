package com.oneloneraven.deaftly.ui.chat

import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.AppearanceSettings
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ShowTextSize
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.core.settings.TranscribeBanner
import com.oneloneraven.deaftly.core.settings.TranscribeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(
    initial: ChatProfile = ChatProfile(),
    showScheme: ShowScheme? = null,
    showTextSize: ShowTextSize = ShowTextSize.Default,
    firstRunDone: Boolean = true,
    textSize: ChatTextSize = ChatTextSize.Default,
    sidesSwapped: Boolean = false,
    theme: ThemeMode = ThemeMode.System,
    names: PersonalNames = PersonalNames(),
    bannerFacesThem: Boolean = true,
    marking: MarkingLevel = MarkingLevel.Default,
    keepScreenOn: Boolean = true,
    welcomeHidden: Boolean = false,
    highContrast: Boolean = false,
) : SettingsRepository {
    private val profile = MutableStateFlow(initial)
    private val scheme = MutableStateFlow(showScheme)
    private val showSize = MutableStateFlow(showTextSize)
    private val firstRun = MutableStateFlow(firstRunDone)
    private val size = MutableStateFlow(textSize)
    private val swapped = MutableStateFlow(sidesSwapped)
    private val look = MutableStateFlow(AppearanceSettings(theme, welcomeHidden, highContrast))
    private val personal = MutableStateFlow(names)
    private val banner = MutableStateFlow(TranscribeBanner(facesThem = bannerFacesThem))
    private val voice = MutableStateFlow(TranscribeSettings(marking, keepScreenOn))

    override val chatProfile: Flow<ChatProfile> = profile

    override val showScheme: Flow<ShowScheme?> = scheme

    override val showTextSize: Flow<ShowTextSize> = showSize

    override val firstRunDone: Flow<Boolean> = firstRun

    override val chatTextSize: Flow<ChatTextSize> = size

    override val chatSidesSwapped: Flow<Boolean> = swapped

    override val transcribeBanner: Flow<TranscribeBanner> = banner

    override val appearance: Flow<AppearanceSettings> = look

    override val personalNames: Flow<PersonalNames> = personal

    override val transcribeSettings: Flow<TranscribeSettings> = voice

    val saved: ChatProfile get() = profile.value

    val savedNames: PersonalNames get() = personal.value

    override suspend fun updateChatProfile(change: (ChatProfile) -> ChatProfile): Boolean {
        profile.value = change(profile.value)
        return true
    }

    override suspend fun setFirstRunDone(): Boolean {
        firstRun.value = true
        return true
    }

    override suspend fun setShowScheme(scheme: ShowScheme): Boolean {
        this.scheme.value = scheme
        return true
    }

    override suspend fun setShowTextSize(size: ShowTextSize): Boolean {
        showSize.value = size
        return true
    }

    override suspend fun setChatTextSize(size: ChatTextSize): Boolean {
        this.size.value = size
        return true
    }

    override suspend fun updateChatSidesSwapped(change: (Boolean) -> Boolean): Boolean {
        swapped.value = change(swapped.value)
        return true
    }

    override suspend fun updateTranscribeBanner(change: (TranscribeBanner) -> TranscribeBanner): Boolean {
        banner.value = change(banner.value)
        return true
    }

    override suspend fun updateAppearance(change: (AppearanceSettings) -> AppearanceSettings): Boolean {
        look.update(change)
        return true
    }

    override suspend fun updatePersonalNames(change: (PersonalNames) -> PersonalNames): Boolean {
        personal.update(change)
        return true
    }

    override suspend fun updateTranscribeSettings(change: (TranscribeSettings) -> TranscribeSettings): Boolean {
        voice.update(change)
        return true
    }
}
