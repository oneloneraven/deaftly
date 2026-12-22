package com.oneloneraven.deaftly.ui.settings

import com.oneloneraven.deaftly.core.chat.ChatProfile
import com.oneloneraven.deaftly.core.chat.ColourRole
import com.oneloneraven.deaftly.core.settings.PersonalNames
import com.oneloneraven.deaftly.core.settings.ShowScheme
import com.oneloneraven.deaftly.core.settings.ThemeMode
import com.oneloneraven.deaftly.core.template.Template
import com.oneloneraven.deaftly.ui.chat.FakeSettingsRepository
import com.oneloneraven.deaftly.ui.home.FakeTemplateRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val builtInA = Template("a", "A", "Everyday", "Hello", builtIn = true)
    private val builtInB = Template("b", "B", "Everyday", "Bye", builtIn = true)

    private fun TestScope.viewModel(
        settings: FakeSettingsRepository,
        templates: FakeTemplateRepository = FakeTemplateRepository(listOf(builtInA, builtInB), listOf(builtInA, builtInB)),
    ): SettingsViewModel =
        SettingsViewModel(settings, templates).also {
            it.state.launchIn(backgroundScope)
            advanceUntilIdle()
        }

    private fun SettingsViewModel.ready() = assertIs<SettingsUiState.Ready>(state.value)

    @Test
    fun reportsTheStoredSettings() =
        runTest {
            val viewModel =
                viewModel(FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green), ShowScheme.YellowOnBlack))

            assertEquals(
                SettingsUiState.Ready(
                    ChatProfile("Alex", ColourRole.Green),
                    ShowScheme.YellowOnBlack,
                    ThemeMode.System,
                    hiddenBuiltIns = 0,
                    editedBuiltIns = 0,
                    names = PersonalNames(),
                    welcomeHidden = false,
                    highContrast = false,
                    sidesSwapped = false,
                ),
                viewModel.ready(),
            )
        }

    @Test
    fun choosingAThemeModeSavesItAndIsReported() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)

            viewModel.setThemeMode(ThemeMode.Dark)

            assertEquals(ThemeMode.Dark, settings.appearance.first().themeMode)
            assertEquals(ThemeMode.Dark, viewModel.ready().themeMode)
        }

    @Test
    fun reportsHowManyBuiltInTemplatesAreHidden() =
        runTest {
            val templates = FakeTemplateRepository(listOf(builtInA), listOf(builtInA, builtInB))
            val viewModel = viewModel(FakeSettingsRepository(), templates)

            assertEquals(1, viewModel.ready().hiddenBuiltIns)
        }

    @Test
    fun restoringBringsBackOnlyTheHiddenBuiltInsAndLeavesEditsAlone() =
        runTest {
            val edited = builtInA.copy(title = "Mine")
            val templates = FakeTemplateRepository(listOf(edited), listOf(builtInA, builtInB))
            val viewModel = viewModel(FakeSettingsRepository(), templates)

            viewModel.restoreBuiltInTemplates()

            assertEquals(listOf(edited, builtInB), templates.snapshot)
            assertEquals(0, viewModel.ready().hiddenBuiltIns)
        }

    @Test
    fun reportsHowManyBuiltInTemplatesAreEdited() =
        runTest {
            val templates = FakeTemplateRepository(listOf(builtInA.copy(title = "Mine")), listOf(builtInA, builtInB))
            val viewModel = viewModel(FakeSettingsRepository(), templates)

            assertEquals(1, viewModel.ready().editedBuiltIns)
        }

    @Test
    fun restoringAllUndoesEditsAndBringsBackHiddenBuiltIns() =
        runTest {
            val templates = FakeTemplateRepository(listOf(builtInA.copy(title = "Mine")), listOf(builtInA, builtInB))
            val viewModel = viewModel(FakeSettingsRepository(), templates)

            viewModel.restoreAllBuiltInTemplates()

            assertEquals(listOf(builtInA, builtInB), templates.snapshot)
            assertEquals(0, viewModel.ready().hiddenBuiltIns)
            assertEquals(0, viewModel.ready().editedBuiltIns)
        }

    @Test
    fun changingTheNameKeepsTheColourAndViceVersa() =
        runTest {
            val settings = FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green))
            val viewModel = viewModel(settings)

            viewModel.changeProfile { it.copy(name = "Sam") }
            assertEquals(ChatProfile("Sam", ColourRole.Green), settings.saved)
            viewModel.changeProfile { it.copy(colour = ColourRole.Red) }
            assertEquals(ChatProfile("Sam", ColourRole.Red), settings.saved)
            viewModel.changeProfile { it.copy(otherColour = ColourRole.Blue) }
            assertEquals(ChatProfile("Sam", ColourRole.Red, ColourRole.Blue), settings.saved)
        }

    @Test
    fun choosingAShowSchemeStoresIt() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)

            viewModel.setShowScheme(ShowScheme.WhiteOnBlack)

            assertEquals(ShowScheme.WhiteOnBlack, viewModel.ready().showScheme)
        }

    @Test
    fun reportsTheStoredNames() =
        runTest {
            val names =
                PersonalNames("Amira", "Hassan", legalNameDiffers = true, legalName = "Amira Fatima Hassan", useFirstNameInChats = true)

            assertEquals(names, viewModel(FakeSettingsRepository(names = names)).ready().names)
        }

    @Test
    fun eachNameFieldSavesWithoutDisturbingTheOthers() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)

            viewModel.changeNames { it.copy(firstName = "Amira") }
            viewModel.changeNames { it.copy(lastName = "Hassan") }
            viewModel.changeNames { it.copy(legalNameDiffers = true) }
            viewModel.changeNames { it.copy(legalName = "Amira Fatima Hassan") }
            viewModel.changeNames { it.copy(useFirstNameInChats = true) }

            assertEquals(
                PersonalNames("Amira", "Hassan", legalNameDiffers = true, legalName = "Amira Fatima Hassan", useFirstNameInChats = true),
                settings.savedNames,
            )
            assertEquals(settings.savedNames, viewModel.ready().names)
        }

    @Test
    fun savingNamesLeavesTheChatProfileAlone() =
        runTest {
            val settings = FakeSettingsRepository(ChatProfile("Alex", ColourRole.Green))
            val viewModel = viewModel(settings)

            viewModel.changeNames { it.copy(firstName = "Amira") }

            assertEquals(ChatProfile("Alex", ColourRole.Green), settings.saved)
        }

    @Test
    fun hidingTheWelcomeTextSavesItAndIsReported() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)

            viewModel.setWelcomeHidden(true)
            advanceUntilIdle()

            assertTrue(settings.appearance.first().hubWelcomeHidden)
            assertTrue(viewModel.ready().welcomeHidden)
        }

    @Test
    fun turningOnHighContrastSavesItAndIsReported() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)

            viewModel.setHighContrast(true)
            advanceUntilIdle()

            assertTrue(settings.appearance.first().highContrast)
            assertTrue(viewModel.ready().highContrast)
        }

    @Test
    fun turningOnRotateWithPhoneSavesItAndIsReported() =
        runTest {
            val settings = FakeSettingsRepository()
            val viewModel = viewModel(settings)

            viewModel.setRotateWithPhone(true)
            advanceUntilIdle()

            assertTrue(settings.appearance.first().rotateWithPhone)
            assertTrue(viewModel.ready().rotateWithPhone)
        }

    @Test
    fun reportsWhetherTheChatSidesAreSwapped() =
        runTest {
            assertTrue(viewModel(FakeSettingsRepository(sidesSwapped = true)).ready().sidesSwapped)
        }
}
