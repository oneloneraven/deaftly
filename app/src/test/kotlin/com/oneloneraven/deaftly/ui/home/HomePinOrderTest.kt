package com.oneloneraven.deaftly.ui.home

import androidx.lifecycle.SavedStateHandle
import com.oneloneraven.deaftly.core.template.Template
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class HomePinOrderTest {
    private val checkIn = Template("check-in", "Check in", "Everyday", "Hi! I'm deaf.", pinned = true)
    private val order = Template("order", "Order food", "Food & drink", "Could I have a coffee please?", pinned = true)
    private val doctor = Template("doctor", "At the doctor's", "Health", "Please write it down.", pinned = true)
    private val cafe = Template("cafe", "Café", "Food & drink", "A flat white, please.")
    private val repository = FakeTemplateRepository(listOf(checkIn, order, doctor, cafe))

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel() =
        HomeViewModel(repository, SavedStateHandle()).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.state.collect {} }
        }

    private fun HomeViewModel.pinnedIds() = state.value.pinned.map { it.id }

    @Test
    fun movingDownSwapsWithTheNextPinnedTemplate() =
        runTest {
            val viewModel = viewModel()

            viewModel.movePinned("check-in", 1)

            assertEquals(listOf("order", "check-in", "doctor"), viewModel.pinnedIds())
        }

    @Test
    fun movingUpSwapsWithThePreviousPinnedTemplate() =
        runTest {
            val viewModel = viewModel()

            viewModel.movePinned("doctor", 1)

            assertEquals(listOf("check-in", "doctor", "order"), viewModel.pinnedIds())
        }

    @Test
    fun aDragCanMoveATemplateSeveralPlaces() =
        runTest {
            val viewModel = viewModel()

            viewModel.movePinned("doctor", 0)

            assertEquals(listOf("doctor", "check-in", "order"), viewModel.pinnedIds())
        }

    @Test
    fun movingPastEitherEndChangesNothing() =
        runTest {
            val viewModel = viewModel()

            viewModel.movePinned("check-in", -1)
            viewModel.movePinned("doctor", 3)

            assertEquals(listOf("check-in", "order", "doctor"), viewModel.pinnedIds())
        }

    @Test
    fun whileFilteredAMoveIsAmongTheTemplatesShown() =
        runTest {
            val viewModel = viewModel()
            viewModel.onQueryChange("please")

            viewModel.movePinned("doctor", 0)
            viewModel.onClearSearch()

            assertEquals(listOf("check-in", "doctor", "order"), viewModel.pinnedIds())
        }

    @Test
    fun reorderingPinsLeavesTheCategoryOrderAlone() =
        runTest {
            val viewModel = viewModel()

            viewModel.movePinned("doctor", 0)

            assertEquals(listOf("Everyday", "Food & drink", "Health"), viewModel.state.value.categories)
        }
}
