package com.oneloneraven.deaftly.storage

import androidx.datastore.core.DataStore
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.AppearanceSettings
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ShowTextSize
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.core.settings.TranscribeBanner
import com.oneloneraven.deaftly.core.settings.VoiceTypingSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class DataStoreSettingsRepository(
    private val store: DataStore<StoreDocument>,
) : SettingsRepository {
    override val showScheme: Flow<ShowScheme?> = store.data.map { it.settings.showScheme?.toDomain() }.distinctUntilChanged()

    override val chatProfile: Flow<ChatProfile> =
        store.data
            .map { it.settings.chatProfile() }
            .distinctUntilChanged()

    override val firstRunDone: Flow<Boolean> = store.data.map { it.settings.firstRunDone }.distinctUntilChanged()

    override val showTextSize: Flow<ShowTextSize> =
        store.data.map { it.settings.showTextSize?.toDomain() ?: ShowTextSize.Default }.distinctUntilChanged()

    override val chatTextSize: Flow<ChatTextSize> =
        store.data.map { it.settings.chatTextSize?.toDomain() ?: ChatTextSize.Default }.distinctUntilChanged()

    override val chatSidesSwapped: Flow<Boolean> = store.data.map { it.settings.chatSidesSwapped }.distinctUntilChanged()

    override val transcribeBanner: Flow<TranscribeBanner> =
        store.data
            .map {
                TranscribeBanner(
                    it.settings.transcribeBannerFacesThem,
                    it.settings.transcribeBannerHidden,
                )
            }.distinctUntilChanged()

    override val appearance: Flow<AppearanceSettings> = store.data.map { it.settings.appearance() }.distinctUntilChanged()

    override val personalNames: Flow<PersonalNames> =
        store.data
            .map {
                it.settings.personalNames()
            }.distinctUntilChanged()

    override val voiceTyping: Flow<VoiceTypingSettings> =
        store.data.map { it.settings.voiceTyping() }.distinctUntilChanged()

    override suspend fun setShowScheme(scheme: ShowScheme) {
        store.updateData { document -> document.copy(settings = document.settings.copy(showScheme = scheme.toDto())) }
    }

    override suspend fun setFirstRunDone() {
        store.updateData { document -> document.copy(settings = document.settings.copy(firstRunDone = true)) }
    }

    override suspend fun setShowTextSize(size: ShowTextSize) {
        store.updateData { document -> document.copy(settings = document.settings.copy(showTextSize = size.toDto())) }
    }

    override suspend fun setChatTextSize(size: ChatTextSize) {
        store.updateData { document -> document.copy(settings = document.settings.copy(chatTextSize = size.toDto())) }
    }

    override suspend fun setChatSidesSwapped(swapped: Boolean) {
        store.updateData { document -> document.copy(settings = document.settings.copy(chatSidesSwapped = swapped)) }
    }

    override suspend fun updateTranscribeBanner(change: (TranscribeBanner) -> TranscribeBanner) {
        store.updateData { document ->
            val changed = change(TranscribeBanner(document.settings.transcribeBannerFacesThem, document.settings.transcribeBannerHidden))
            document.copy(
                settings = document.settings.copy(transcribeBannerFacesThem = changed.facesThem, transcribeBannerHidden = changed.hidden),
            )
        }
    }

    override suspend fun updateAppearance(change: (AppearanceSettings) -> AppearanceSettings) {
        store.updateData { document ->
            val changed = change(document.settings.appearance())
            document.copy(
                settings =
                    document.settings.copy(
                        themeMode = changed.themeMode.toDto(),
                        hubWelcomeHidden = changed.hubWelcomeHidden,
                        highContrast = changed.highContrast,
                        rotateWithPhone = changed.rotateWithPhone,
                    ),
            )
        }
    }

    override suspend fun updatePersonalNames(change: (PersonalNames) -> PersonalNames) {
        store.updateData { document ->
            val settings = document.settings
            val names = change(settings.personalNames())
            document.copy(
                settings =
                    settings.copy(
                        firstName = names.firstName,
                        lastName = names.lastName,
                        legalNameDiffers = names.legalNameDiffers,
                        legalName = names.legalName,
                        useFirstNameInChats = names.useFirstNameInChats,
                    ),
            )
        }
    }

    override suspend fun updateVoiceTyping(change: (VoiceTypingSettings) -> VoiceTypingSettings) {
        store.updateData { document ->
            val changed = change(document.settings.voiceTyping())
            document.copy(
                settings =
                    document.settings.copy(
                        markingLevel = changed.markingLevel.toDto(),
                        keepScreenOn = changed.keepScreenOn,
                        hideFillerWords = changed.hideFillerWords,
                    ),
            )
        }
    }

    override suspend fun updateChatProfile(change: (ChatProfile) -> ChatProfile) {
        store.updateData { document ->
            val profile = change(document.settings.chatProfile())
            document.copy(
                settings =
                    document.settings.copy(
                        chatName = profile.name?.trim()?.takeIf { it.isNotEmpty() },
                        chatColour = profile.colour.toDto(),
                        chatOtherColour = profile.otherColour.toDto(),
                    ),
            )
        }
    }
}

private fun SettingsDto.chatProfile() =
    ChatProfile(chatName, chatColour?.toDomain() ?: ColourRole.Indigo, chatOtherColour?.toDomain() ?: ColourRole.Orange)

private fun SettingsDto.personalNames() = PersonalNames(firstName, lastName, legalNameDiffers, legalName, useFirstNameInChats)

private fun SettingsDto.appearance() =
    AppearanceSettings(themeMode?.toDomain() ?: ThemeMode.System, hubWelcomeHidden, highContrast, rotateWithPhone)

private fun SettingsDto.voiceTyping() = VoiceTypingSettings(markingLevel?.toDomain() ?: MarkingLevel.Default, keepScreenOn, hideFillerWords)
