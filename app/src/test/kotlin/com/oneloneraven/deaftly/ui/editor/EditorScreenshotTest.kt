package com.oneloneraven.deaftly.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.template.PersonalField
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.components.SheetBody
import com.oneloneraven.deaftly.ui.components.SheetHandle
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.theme.Deaftly
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.editor"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h1250dp")
class EditorScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    @get:Rule
    val testName = TestName()

    private fun screen(
        id: String?,
        dark: Boolean,
        interact: (EditorViewModel) -> Unit = {},
    ) {
        val repository = EditorTestRepository(editorTemplates, originals = listOf(builtInOrderFood))
        val viewModel =
            EditorViewModel(
                id,
                repository,
                SavedStateHandle(),
                flowOf(editorNames),
                editorStrings,
                newId = { "new-id" },
            )
        composeRule.setContent { AppTheme(darkTheme = dark) { EditorScreen(viewModel) {} } }
        composeRule.waitForIdle()
        interact(viewModel)
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    private fun sheet(
        id: String,
        dark: Boolean,
        change: (EditorDraft) -> EditorDraft,
    ) {
        val draft = change(EditorDraft.from(editorTemplates.first { it.id == id }))
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                Surface(color = Deaftly.colors.surface, shape = Deaftly.shapes.sheet) {
                    Column {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SheetHandle() }
                        SheetBody("Placeholder", action = deletePlaceholder(draft) {}) {
                            PlaceholderSheetContent(draft, editorNames) {}
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    private fun scanned(draft: EditorDraft) = draft.select("menu item").updateSelected { it.copy(repeatable = true) }

    private fun listed(draft: EditorDraft) = draft.select("thing")

    private fun named(draft: EditorDraft) = draft.select("name").updateSelected { it.filledBy(FillMethod.MyName) }

    @Test
    fun newTemplateLightTheme() = screen(null, dark = false)

    @Test
    fun newTemplateDarkTheme() = screen(null, dark = true)

    @Test
    @Config(fontScale = 2f, qualifiers = "en-rGB-w390dp-h1500dp")
    fun newTemplateLargeFontScale() = screen(null, dark = false)

    @Test
    fun orderFoodLightTheme() = screen("order-food", dark = false)

    @Test
    fun orderFoodDarkTheme() = screen("order-food", dark = true)

    @Test
    @Config(fontScale = 2f, qualifiers = "en-rGB-w390dp-h1700dp")
    fun orderFoodLargeFontScale() = screen("order-food", dark = false)

    @Test
    fun newCategoryLightTheme() =
        screen("my-note", dark = false) {
            composeRule.onNodeWithContentDescription("Category").performClick()
            composeRule.onNodeWithText("Create new…").performClick()
        }

    @Test
    fun validationErrorsLightTheme() =
        screen(null, dark = false) { viewModel ->
            viewModel.edit { it.copy(category = "") }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Save template").performClick()
        }

    @Test
    fun scannedPlaceholderLightTheme() = sheet("order-food", dark = false, change = ::scanned)

    @Test
    fun scannedPlaceholderDarkTheme() = sheet("order-food", dark = true, change = ::scanned)

    @Test
    @Config(fontScale = 2f, qualifiers = "en-rGB-w390dp-h1900dp")
    fun scannedPlaceholderLargeFontScale() = sheet("order-food", dark = false, change = ::scanned)

    @Test
    fun listPlaceholderLightTheme() = sheet("my-note", dark = false, change = ::listed)

    @Test
    fun listPlaceholderDarkTheme() = sheet("my-note", dark = true, change = ::listed)

    @Test
    @Config(fontScale = 2f, qualifiers = "en-rGB-w390dp-h2200dp")
    fun listPlaceholderLargeFontScale() = sheet("my-note", dark = false, change = ::listed)

    @Test
    fun namePlaceholderLightTheme() = sheet("my-note", dark = false, change = ::named)

    @Test
    fun newPlaceholderLightTheme() = sheet("my-note", dark = false, change = EditorDraft::startPlaceholder)

    @Test
    fun keyNameClashLightTheme() = sheet("my-note", dark = false) { it.select("thing").renameSelected("name") }
}
