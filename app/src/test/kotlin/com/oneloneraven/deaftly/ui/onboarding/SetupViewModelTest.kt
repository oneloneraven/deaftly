package com.oneloneraven.deaftly.ui.onboarding

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.SettingsRepository
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SetupViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val names = PersonalNames(firstName = "Amara", lastName = "Okafor")

    private fun SetupViewModel.ready() = assertIs<SetupState.Ready>(state.value)

    @Test
    fun startsOnAboutYouWithTheStoredSettings() {
        val settings = FakeSettingsRepository(ChatProfile("Kez", ColourRole.Green), names = names, sidesSwapped = true)

        assertEquals(
            SetupState.Ready(SetupStep.AboutYou, names, ChatProfile("Kez", ColourRole.Green), sidesSwapped = true),
            SetupViewModel(settings, SavedStateHandle()).ready(),
        )
    }

    @Test
    fun editsStayInTheDraftUntilNext() {
        val settings = FakeSettingsRepository()
        val viewModel = SetupViewModel(settings, SavedStateHandle())

        viewModel.changeNames { it.copy(firstName = "Jamal") }

        assertEquals(PersonalNames(), settings.savedNames)
        assertEquals("Jamal", viewModel.ready().names.firstName)
    }

    @Test
    fun nextSavesTheNamesAndMovesToChats() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = SetupViewModel(settings, SavedStateHandle())
            viewModel.changeNames { names }

            viewModel.next()

            assertEquals(names, settings.savedNames)
            assertEquals(SetupStep.Chats, viewModel.ready().step)
        }

    @Test
    fun whatWasEnteredSurvivesRecreation() {
        val savedState = SavedStateHandle()
        val first = SetupViewModel(FakeSettingsRepository(), savedState)
        first.changeNames { names }
        first.next()
        first.changeProfile { it.copy(colour = ColourRole.Blue, otherColour = ColourRole.Gold) }

        val second = SetupViewModel(FakeSettingsRepository(), savedState)

        assertEquals(first.ready(), second.ready())
        assertEquals(SetupStep.Chats, second.ready().step)
    }

    @Test
    fun savedEntriesThatCannotBeReadAreIgnored() {
        val savedState = SavedStateHandle(mapOf("setup" to "not json"))

        assertEquals(names, SetupViewModel(FakeSettingsRepository(names = names), savedState).ready().names)
    }

    @Test
    fun backReturnsToAboutYou() {
        val viewModel = SetupViewModel(FakeSettingsRepository(), SavedStateHandle())
        viewModel.next()

        viewModel.back()

        assertEquals(SetupStep.AboutYou, viewModel.ready().step)
    }

    @Test
    fun finishSavesTheChatChoicesAndThenLeaves() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = SetupViewModel(settings, SavedStateHandle())
            viewModel.next()
            viewModel.changeNames { it.copy(useFirstNameInChats = true) }
            viewModel.changeProfile { it.copy(colour = ColourRole.Blue, otherColour = ColourRole.Gold) }
            var left = false

            viewModel.finish { left = true }

            assertTrue(left)
            assertEquals(ChatProfile(colour = ColourRole.Blue, otherColour = ColourRole.Gold), settings.saved)
            assertTrue(settings.savedNames.useFirstNameInChats)
        }

    @Test
    fun finishStaysWhenTheChoicesCannotBeSaved() =
        runTest {
            val settings =
                object : SettingsRepository by FakeSettingsRepository() {
                    override suspend fun updateChatProfile(change: (ChatProfile) -> ChatProfile): Boolean = false
                }
            val viewModel = SetupViewModel(settings, SavedStateHandle())
            viewModel.changeProfile { it.copy(colour = ColourRole.Blue) }
            var left = false

            viewModel.finish { left = true }

            assertFalse(left)
            assertEquals(ColourRole.Blue, viewModel.ready().profile.colour)
        }
}
