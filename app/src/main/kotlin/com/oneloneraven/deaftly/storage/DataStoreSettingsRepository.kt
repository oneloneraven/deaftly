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
import com.oneloneraven.deaftly.core.settings.TranscribeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

// Someone whose settings can't be read isn't new, so they shouldn't get the welcome again.
private val UnreadableStore = StoreDocument(STORE_VERSION, emptyList(), SettingsDto(firstRunDone = true))

class DataStoreSettingsRepository(
    private val store: DataStore<StoreDocument>,
    private val notices: StorageNotices = StorageNotices(),
) : SettingsRepository {
    private val documents = store.readable { UnreadableStore }

    override val showScheme: Flow<ShowScheme?> = documents.map { it.settings.showScheme?.toDomain() }.distinctUntilChanged()

    override val chatProfile: Flow<ChatProfile> =
        documents
            .map { it.settings.chatProfile() }
            .distinctUntilChanged()

    override val firstRunDone: Flow<Boolean> = documents.map { it.settings.firstRunDone }.distinctUntilChanged()

    override val showTextSize: Flow<ShowTextSize> =
        documents.map { it.settings.showTextSize?.toDomain() ?: ShowTextSize.Default }.distinctUntilChanged()

    override val chatTextSize: Flow<ChatTextSize> =
        documents.map { it.settings.chatTextSize?.toDomain() ?: ChatTextSize.Default }.distinctUntilChanged()

    override val chatSidesSwapped: Flow<Boolean> = documents.map { it.settings.chatSidesSwapped }.distinctUntilChanged()

    override val transcribeBanner: Flow<TranscribeBanner> =
        documents
            .map {
                TranscribeBanner(
                    it.settings.transcribeBannerFacesThem,
                    it.settings.transcribeBannerHidden,
                )
            }.distinctUntilChanged()

    override val appearance: Flow<AppearanceSettings> = documents.map { it.settings.appearance() }.distinctUntilChanged()

    override val personalNames: Flow<PersonalNames> =
        documents
            .map {
                it.settings.personalNames()
            }.distinctUntilChanged()

    override val transcribeSettings: Flow<TranscribeSettings> =
        documents.map { it.settings.transcribeSettings() }.distinctUntilChanged()

    override suspend fun setShowScheme(scheme: ShowScheme): Boolean =
        store.save(notices) { document -> document.copy(settings = document.settings.copy(showScheme = scheme.toDto())) }

    override suspend fun setFirstRunDone(): Boolean =
        store.saveQuietly { document -> document.copy(settings = document.settings.copy(firstRunDone = true)) }

    override suspend fun setShowTextSize(size: ShowTextSize): Boolean =
        store.save(notices) { document -> document.copy(settings = document.settings.copy(showTextSize = size.toDto())) }

    override suspend fun setChatTextSize(size: ChatTextSize): Boolean =
        store.save(notices) { document -> document.copy(settings = document.settings.copy(chatTextSize = size.toDto())) }

    override suspend fun updateChatSidesSwapped(change: (Boolean) -> Boolean): Boolean =
        store.save(notices) { document ->
            document.copy(settings = document.settings.copy(chatSidesSwapped = change(document.settings.chatSidesSwapped)))
        }

    override suspend fun updateTranscribeBanner(change: (TranscribeBanner) -> TranscribeBanner): Boolean =
        store.save(notices) { document ->
            val changed = change(TranscribeBanner(document.settings.transcribeBannerFacesThem, document.settings.transcribeBannerHidden))
            document.copy(
                settings = document.settings.copy(transcribeBannerFacesThem = changed.facesThem, transcribeBannerHidden = changed.hidden),
            )
        }

    override suspend fun updateAppearance(change: (AppearanceSettings) -> AppearanceSettings): Boolean =
        store.save(notices) { document ->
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

    override suspend fun updatePersonalNames(change: (PersonalNames) -> PersonalNames): Boolean =
        store.save(notices) { document ->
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

    override suspend fun updateTranscribeSettings(change: (TranscribeSettings) -> TranscribeSettings): Boolean =
        store.save(notices) { document ->
            val changed = change(document.settings.transcribeSettings())
            document.copy(
                settings =
                    document.settings.copy(
                        markingLevel = changed.markingLevel.toDto(),
                        keepScreenOn = changed.keepScreenOn,
                        hideFillerWords = changed.hideFillerWords,
                    ),
            )
        }

    override suspend fun updateChatProfile(change: (ChatProfile) -> ChatProfile): Boolean =
        store.save(notices) { document ->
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

private fun SettingsDto.chatProfile() =
    ChatProfile(chatName, chatColour?.toDomain() ?: ColourRole.Indigo, chatOtherColour?.toDomain() ?: ColourRole.Orange)

private fun SettingsDto.personalNames() = PersonalNames(firstName, lastName, legalNameDiffers, legalName, useFirstNameInChats)

private fun SettingsDto.appearance() =
    AppearanceSettings(themeMode?.toDomain() ?: ThemeMode.System, hubWelcomeHidden, highContrast, rotateWithPhone)

private fun SettingsDto.transcribeSettings() =
    TranscribeSettings(markingLevel?.toDomain() ?: MarkingLevel.Default, keepScreenOn, hideFillerWords)
