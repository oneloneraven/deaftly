package com.oneloneraven.deaftly.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.oneloneraven.deaftly.core.template.RenderedPart
import com.oneloneraven.deaftly.ui.components.SheetBody
import com.oneloneraven.deaftly.ui.components.SheetHandle
import com.oneloneraven.deaftly.ui.theme.AppTheme
import com.oneloneraven.deaftly.ui.theme.Deaftly
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val SCREENSHOT_DIR = "src/test/screenshots"
private const val PACKAGE = "com.oneloneraven.deaftly.ui.home"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class TemplateOptionsScreenshotTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    @get:Rule
    val testName = TestName()

    private val unpinned =
        HomeTemplate("t", "Explain I'm deaf", "Everyday", pinned = false, preview = listOf(RenderedPart.Text("I'm deaf.")))
    private val pinned =
        HomeTemplate(
            id = "o",
            title = "Order food",
            category = "Food & drink",
            pinned = true,
            preview =
                listOf(
                    RenderedPart.Text("Hi! I'm deaf. Could I have "),
                    RenderedPart.Unfilled("item", "Menu item"),
                    RenderedPart.Text(" please? If you have a question, please type it here."),
                ),
        )
    private val categories = listOf("Everyday", "Food & drink", "Health", "Travel")

    @Composable
    private fun Sheet(template: HomeTemplate) {
        Surface(color = Deaftly.colors.surface, shape = Deaftly.shapes.sheet) {
            Column {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { SheetHandle() }
                SheetBody("Template") {
                    val moveUp = {}.takeIf { template.pinned }
                    TemplateOptionsContent(template, categories, TemplateOptionActions({}, {}, {}, {}, onMoveUp = moveUp))
                }
            }
        }
    }

    private fun capture(
        dark: Boolean,
        template: HomeTemplate = pinned,
        beforeCapture: () -> Unit = {},
    ) {
        composeRule.setContent { AppTheme(darkTheme = dark) { Sheet(template) } }
        beforeCapture()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage("$SCREENSHOT_DIR/$PACKAGE.${this::class.simpleName}.${testName.methodName}.png")
    }

    @Test
    fun lightTheme() = capture(dark = false)

    @Test
    fun darkTheme() = capture(dark = true)

    @Test
    @Config(fontScale = 2f)
    fun largeFontScale() = capture(dark = false)

    @Test
    @Config(fontScale = 1.3f)
    fun fontScale130() = capture(dark = false)

    @Test
    @Config(fontScale = 1.5f)
    fun fontScale150() = capture(dark = false)

    @Test
    fun unpinnedTemplate() = capture(dark = false, template = unpinned)

    @Test
    fun categoryMenu() = capture(dark = false) { composeRule.onNodeWithContentDescription("Category").performClick() }

    @Test
    fun newCategoryField() =
        capture(dark = false) {
            composeRule.onNodeWithContentDescription("Category").performClick()
            composeRule.onNodeWithText("Create new…").performClick()
        }
}
