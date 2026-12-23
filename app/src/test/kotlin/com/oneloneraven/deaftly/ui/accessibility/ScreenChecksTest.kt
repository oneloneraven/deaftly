package com.oneloneraven.deaftly.ui.accessibility

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.uncheckedComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertContains
import kotlin.test.assertFailsWith

private val Faint = Color(0xFF5C5C66)
private val Purple = Color(0xFF6A4596)

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenChecksTest {
    @get:Rule
    val composeRule = uncheckedComposeRule("Shows faults on purpose, and runs the checks itself")

    private fun check(
        background: Color = Color.White,
        content: @Composable () -> Unit,
    ) {
        composeRule.setContent { Box(Modifier.fillMaxSize().background(background)) { content() } }
        composeRule.runOnIdle { ScreenChecks.check(composeRule.activity.window.decorView) }
    }

    private fun assertFault(
        expected: String,
        background: Color = Color.White,
        content: @Composable () -> Unit,
    ) {
        assertContains(assertFailsWith<AssertionError> { check(background, content) }.message.orEmpty(), expected)
    }

    @Composable
    private fun Button(
        name: String,
        height: Dp,
    ) = Box(Modifier.size(width = 100.dp, height = height).clickable {}.semantics { contentDescription = name })

    @Test
    fun aControlWithNoNameFails() = assertFault("nothing for a screen reader") { Button("", 48.dp) }

    @Test
    fun aSquashedControlFails() = assertFault("no side can be under") { Button("Squashed", 7.dp) }

    @Test
    fun aSmallControlWithAnotherTooCloseFails() =
        assertFault("\"First\" is smaller") {
            Column {
                Button("First", 30.dp)
                Button("Second", 48.dp)
            }
        }

    @Test
    fun aSmallControlWithRoomAroundItPasses() =
        check {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Button("First", 30.dp)
                Button("Second", 48.dp)
            }
        }

    @Test
    fun faintTextFails() = assertFault("\"Me\" has a contrast", Purple) { BasicText("Me", style = TextStyle(Faint, 16.sp)) }

    @Test
    fun textTheSameColourAsItsBackgroundFails() = assertFault("contrast of 1", Purple) { BasicText("Me", style = TextStyle(Purple, 16.sp)) }

    @Test
    fun faintWordsInsideReadableTextFail() =
        assertFault("has a contrast") {
            BasicText(
                buildAnnotatedString {
                    append("Readable ")
                    withStyle(SpanStyle(color = Faint, background = Purple)) { append("faint") }
                },
            )
        }

    @Test
    fun largeTextPassesWithLessContrast() = check { BasicText("Me", style = TextStyle(Color(0xFF888888), 24.sp)) }

    @Test
    fun smallTextNeedsMoreContrast() = assertFault("needs 4.5") { BasicText("Me", style = TextStyle(Color(0xFF888888), 16.sp)) }

    @Test
    fun faintTextOnADisabledControlPasses() = check(Purple) { BasicText("Me", Modifier.semantics { disabled() }, TextStyle(Faint, 16.sp)) }

    @Test
    fun whatSomethingElseCoversIsLeftOut() =
        check(Purple) {
            BasicText("Me", style = TextStyle(Faint, 16.sp))
            Button("", 20.dp)
            Box(Modifier.fillMaxSize().background(Color.White).semantics { contentDescription = "Cover" })
        }

    @Test
    fun textOnAGradientIsLeftOut() =
        check {
            val shades = Brush.verticalGradient(listOf(Color.White, Purple))
            BasicText("Me", Modifier.size(200.dp).background(shades), TextStyle(Faint, 16.sp))
        }
}
