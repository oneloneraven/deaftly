package com.oneloneraven.deaftly.ui.home

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.templates.builtInTemplates
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class TemplatesScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private fun capture(
        dark: Boolean,
        empty: Boolean = false,
        scrolledToEnd: Boolean = false,
    ) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val templates = if (empty) emptyList() else builtInTemplates(context.resources)
        val viewModel = HomeViewModel(FakeTemplateRepository(templates), SavedStateHandle())
        composeRule.setContent { AppTheme(darkTheme = dark) { TemplatesScreen(viewModel, onNavigate = {}, onClose = {}) } }
        composeRule.waitForIdle()
        if (scrolledToEnd) {
            val list = composeRule.onNode(hasScrollToIndexAction())
            list.performScrollToIndex(list.fetchSemanticsNode().config[SemanticsProperties.CollectionInfo].rowCount - 1)
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage()
    }

    @Test
    fun lightTheme() = capture(dark = false)

    @Test
    fun darkTheme() = capture(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(dark = false)

    @Test
    fun endOfListLightTheme() = capture(dark = false, scrolledToEnd = true)

    @Test
    fun endOfListDarkTheme() = capture(dark = true, scrolledToEnd = true)

    @Test
    @Config(fontScale = 2f)
    fun endOfListLargeFontScale() = capture(dark = false, scrolledToEnd = true)

    @Test
    fun emptyListLightTheme() = capture(dark = false, empty = true)

    @Test
    fun emptyListDarkTheme() = capture(dark = true, empty = true)

    @Test
    @Config(fontScale = 2f)
    fun emptyListLargeFontScale() = capture(dark = false, empty = true)
}
