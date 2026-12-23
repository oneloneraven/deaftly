package com.oneloneraven.deaftly.storage

import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.marking.MarkingLevel
import com.oneloneraven.deaftly.core.settings.ChatTextSize
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ShowTextSize
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.core.settings.VoiceTypingSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DataStoreSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private fun repository(scope: CoroutineScope) =
        DataStoreSettingsRepository(createTemplateStore(File(folder.root, "templates.json"), builtIns, scope))

    @Test
    fun followsTheSystemThemeUntilOneIsChosen() =
        runTest {
            assertEquals(ThemeMode.System, repository(backgroundScope).appearance.first().themeMode)
        }

    @Test
    fun theChosenThemeSurvivesAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).updateAppearance { it.copy(themeMode = ThemeMode.Dark) }
            firstRun.cancelAndJoin()

            assertEquals(ThemeMode.Dark, repository(backgroundScope).appearance.first().themeMode)
        }

    @Test
    fun voiceTypingUsesTheDefaultsUntilChanged() =
        runTest {
            val settings = repository(backgroundScope).voiceTyping.first()

            assertEquals(MarkingLevel.Default, settings.markingLevel)
            assertTrue(settings.keepScreenOn)
            assertTrue(settings.hideFillerWords)
        }

    @Test
    fun voiceTypingChangesSurviveAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).updateVoiceTyping {
                it.copy(markingLevel = MarkingLevel.Off, keepScreenOn = false, hideFillerWords = false)
            }
            firstRun.cancelAndJoin()

            assertEquals(
                VoiceTypingSettings(MarkingLevel.Off, keepScreenOn = false, hideFillerWords = false),
                repository(backgroundScope).voiceTyping.first(),
            )
        }

    @Test
    fun theWelcomeTextShowsByDefault() =
        runTest {
            assertFalse(repository(backgroundScope).appearance.first().hubWelcomeHidden)
        }

    @Test
    fun hidingTheWelcomeTextSurvivesAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).updateAppearance { it.copy(hubWelcomeHidden = true) }
            firstRun.cancelAndJoin()

            assertTrue(repository(backgroundScope).appearance.first().hubWelcomeHidden)
        }

    @Test
    fun rotateWithPhoneIsOffByDefault() =
        runTest {
            assertFalse(repository(backgroundScope).appearance.first().rotateWithPhone)
        }

    @Test
    fun rotateWithPhoneSurvivesAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).updateAppearance { it.copy(rotateWithPhone = true) }
            firstRun.cancelAndJoin()

            assertTrue(repository(backgroundScope).appearance.first().rotateWithPhone)
        }

    @Test
    fun highContrastSurvivesAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).updateAppearance { it.copy(highContrast = true) }
            firstRun.cancelAndJoin()

            assertTrue(repository(backgroundScope).appearance.first().highContrast)
        }

    @Test
    fun hasNoChosenSchemeUntilOneIsSet() =
        runTest {
            assertNull(repository(backgroundScope).showScheme.first())
        }

    @Test
    fun theChosenSchemeSurvivesAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).setShowScheme(ShowScheme.YellowOnBlack)
            firstRun.cancelAndJoin()

            assertEquals(ShowScheme.YellowOnBlack, repository(backgroundScope).showScheme.first())
        }

    @Test
    fun defaultsToNoNameAndTheAccentColourUntilOneIsSet() =
        runTest {
            assertEquals(ChatProfile(null, ColourRole.Indigo), repository(backgroundScope).chatProfile.first())
        }

    @Test
    fun theChatProfileSurvivesAFreshStore() =
        runTest {
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).updateChatProfile { ChatProfile("Alex", ColourRole.Green) }
            firstRun.cancelAndJoin()

            assertEquals(ChatProfile("Alex", ColourRole.Green), repository(backgroundScope).chatProfile.first())
        }

    @Test
    fun theOtherPersonsDefaultColourSurvivesAFreshStoreAndOtherProfileChanges() =
        runTest {
            val firstRun = Job()
            val repository = repository(CoroutineScope(firstRun))
            repository.updateChatProfile { it.copy(otherColour = ColourRole.Gold) }
            repository.updateChatProfile { it.copy(name = "Alex") }
            firstRun.cancelAndJoin()

            assertEquals(ChatProfile("Alex", ColourRole.Indigo, ColourRole.Gold), repository(backgroundScope).chatProfile.first())
        }

    @Test
    fun theOtherPersonStartsOrangeUntilADefaultIsChosen() =
        runTest {
            assertEquals(ColourRole.Orange, repository(backgroundScope).chatProfile.first().otherColour)
        }

    @Test
    fun aBlankNameIsStoredAsNoName() =
        runTest {
            val repository = repository(backgroundScope)

            repository.updateChatProfile { ChatProfile("  ", ColourRole.Red) }

            assertEquals(ChatProfile(null, ColourRole.Red), repository.chatProfile.first())
        }

    @Test
    fun theChatProfileAndTheShowSchemeDoNotOverwriteEachOther() =
        runTest {
            val repository = repository(backgroundScope)

            repository.setShowScheme(ShowScheme.WhiteOnBlack)
            repository.updateChatProfile { ChatProfile("Alex", ColourRole.Blue) }

            assertEquals(ShowScheme.WhiteOnBlack, repository.showScheme.first())
            assertEquals(ChatProfile("Alex", ColourRole.Blue), repository.chatProfile.first())
        }

    @Test
    fun savingTheProfileLeavesTheTemplatesAlone() =
        runTest {
            val store = createTemplateStore(File(folder.root, "templates.json"), builtIns, backgroundScope)

            DataStoreSettingsRepository(store).updateChatProfile { ChatProfile("Alex", ColourRole.Blue) }

            assertEquals(
                builtIns,
                store.data
                    .first()
                    .templates
                    .map { it.toDomain() },
            )
        }

    @Test
    fun firstRunIsNotDoneUntilMarkedAndThenStaysDone() =
        runTest {
            val firstRun = Job()
            val before = repository(CoroutineScope(firstRun))
            assertEquals(false, before.firstRunDone.first())
            before.setFirstRunDone()
            firstRun.cancelAndJoin()

            assertEquals(true, repository(backgroundScope).firstRunDone.first())
        }

    @Test
    fun theChatDisplayDefaultsToMediumTextWithSidesAsTheyWere() =
        runTest {
            val repository = repository(backgroundScope)

            assertEquals(ChatTextSize.Medium, repository.chatTextSize.first())
            assertEquals(false, repository.chatSidesSwapped.first())
        }

    @Test
    fun showOpensAtMediumUntilASizeIsChosenAndTheChoiceSurvivesAFreshStore() =
        runTest {
            val firstRun = Job()
            val before = repository(CoroutineScope(firstRun))
            assertEquals(ShowTextSize.Medium, before.showTextSize.first())
            before.setShowTextSize(ShowTextSize.Small)
            firstRun.cancelAndJoin()

            assertEquals(ShowTextSize.Small, repository(backgroundScope).showTextSize.first())
        }

    @Test
    fun theChatTextSizeAndSwappedSidesSurviveAFreshStore() =
        runTest {
            val firstRun = Job()
            val before = repository(CoroutineScope(firstRun))
            before.setChatTextSize(ChatTextSize.ExtraLarge)
            before.updateChatSidesSwapped { true }
            firstRun.cancelAndJoin()

            val after = repository(backgroundScope)
            assertEquals(ChatTextSize.ExtraLarge, after.chatTextSize.first())
            assertEquals(true, after.chatSidesSwapped.first())
        }

    @Test
    fun switchingSidesTwiceAtOnceEndsWhereItStarted() =
        runTest {
            val repository = repository(backgroundScope)

            listOf(launch { repository.updateChatSidesSwapped { !it } }, launch { repository.updateChatSidesSwapped { !it } }).joinAll()

            assertEquals(false, repository.chatSidesSwapped.first())
        }

    @Test
    fun theChatDisplaySettingsDoNotOverwriteTheProfile() =
        runTest {
            val repository = repository(backgroundScope)

            repository.updateChatProfile { ChatProfile("Alex", ColourRole.Blue) }
            repository.setChatTextSize(ChatTextSize.Small)
            repository.updateChatSidesSwapped { true }

            assertEquals(ChatProfile("Alex", ColourRole.Blue), repository.chatProfile.first())
        }

    @Test
    fun hasNoNamesAndDoesNotUseTheFirstNameInChatsUntilTheyAreSet() =
        runTest {
            assertEquals(PersonalNames(), repository(backgroundScope).personalNames.first())
        }

    @Test
    fun thePersonalNamesAndFlagsSurviveAFreshStore() =
        runTest {
            val names =
                PersonalNames("Amira", "Hassan", legalNameDiffers = true, legalName = "Amira Fatima Hassan", useFirstNameInChats = true)
            val firstRun = Job()
            repository(CoroutineScope(firstRun)).updatePersonalNames { names }
            firstRun.cancelAndJoin()

            assertEquals(names, repository(backgroundScope).personalNames.first())
        }

    @Test
    fun anOldStoreWithoutNamesLoadsWithEmptyDefaults() =
        runTest {
            File(folder.root, "templates.json").writeText(
                """{"version":2,"templates":[],"settings":{"chatName":"Alex","firstRunDone":true}}""",
            )

            val repository = repository(backgroundScope)

            assertEquals(PersonalNames(), repository.personalNames.first())
            assertEquals(ChatProfile("Alex", ColourRole.Indigo), repository.chatProfile.first())
        }

    @Test
    fun theNamesDoNotOverwriteTheChatProfile() =
        runTest {
            val repository = repository(backgroundScope)

            repository.updateChatProfile { ChatProfile("Alex", ColourRole.Blue) }
            repository.updatePersonalNames { PersonalNames(firstName = "Amira") }

            assertEquals(ChatProfile("Alex", ColourRole.Blue), repository.chatProfile.first())
            assertEquals("Amira", repository.personalNames.first().firstName)
        }

    @Test
    fun concurrentNameChangesAreAllKept() =
        runTest {
            val repository = repository(backgroundScope)

            listOf<(PersonalNames) -> PersonalNames>(
                { it.copy(firstName = "Amira") },
                { it.copy(lastName = "Okafor") },
                { it.copy(legalNameDiffers = true) },
            ).map { change -> launch { repository.updatePersonalNames(change) } }.joinAll()

            assertEquals(PersonalNames(firstName = "Amira", lastName = "Okafor", legalNameDiffers = true), repository.personalNames.first())
        }
}
