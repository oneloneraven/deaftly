package com.oneloneraven.deaftly.ui.hub

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.theme.AppTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val BODY =
    "Deaftly is made by One Lone Raven. Our apps are free for individuals, without ads or paywalls, " +
        "and we don’t harvest or sell your data. We can do this because of the generosity of our patrons, " +
        "so if you find this app useful or you like what we do, please consider supporting us."

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class PatreonFooterTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val opened = mutableListOf<String>()
    private var failToOpen = false

    private val uriHandler =
        object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
                if (failToOpen) throw ActivityNotFoundException()
            }
        }

    @Before
    fun setUp() {
        composeRule.enableAccessibilityChecks()
        composeRule.setContent {
            CompositionLocalProvider(LocalUriHandler provides uriHandler) { AppTheme { HubScreen(onNavigate = {}) } }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun theHubEndsWithTheSupportMessage() {
        val body = composeRule.onNodeWithText(BODY).performScrollTo().assertIsDisplayed()
        val share = composeRule.onNodeWithText("Share").fetchSemanticsNode().boundsInRoot
        assertTrue(body.fetchSemanticsNode().boundsInRoot.top > share.bottom)
        composeRule.onRoot().tryPerformAccessibilityChecks()
    }

    @Test
    fun theLinkIsCopiedWhenNoBrowserCanOpenIt() {
        failToOpen = true
        composeRule.onNodeWithText("patreon.com/oneloneraven").performScrollTo().performClick()
        composeRule.waitForIdle()

        val clipboard = ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)
        assertEquals("https://www.patreon.com/oneloneraven", clipboard.primaryClip?.getItemAt(0)?.text)
    }

    @Test
    fun theLinkIsAButtonWithAFullTouchTarget() {
        composeRule
            .onNodeWithText("patreon.com/oneloneraven")
            .performScrollTo()
            .assertHasClickAction()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun theLinkOpensOneLoneRavensPatreon() {
        composeRule.onNodeWithText("patreon.com/oneloneraven").performScrollTo().performClick()

        assertEquals(listOf("https://www.patreon.com/oneloneraven"), opened)
    }
}
