package com.oneloneraven.deaftly

import android.Manifest
import androidx.annotation.StringRes
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val WAIT_MILLIS = 30_000L
private const val MESSAGE = "Is this seat taken?"

@RunWith(AndroidJUnit4::class)
class JourneysTest {
    @get:Rule(order = 0)
    val microphone: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun text(
        @StringRes id: Int,
    ) = composeRule.activity.getString(id)

    private fun shows(matcher: SemanticsMatcher) = composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    private fun waitFor(matcher: SemanticsMatcher) = composeRule.waitUntil(matcher.description, WAIT_MILLIS) { shows(matcher) }

    private fun waitForText(
        @StringRes id: Int,
    ) = waitFor(hasText(text(id)))

    private fun tap(matcher: SemanticsMatcher) {
        waitFor(matcher)
        composeRule.onNode(matcher).performClick()
    }

    private fun tapText(
        @StringRes id: Int,
    ) = tap(hasText(text(id)) and hasClickAction() and isEnabled())

    private fun tapIcon(
        @StringRes id: Int,
    ) = tap(hasContentDescription(text(id)))

    private fun openFromHub(
        @StringRes id: Int,
    ) {
        waitForText(id)
        composeRule.onNode(hasText(text(id)) and hasClickAction()).performScrollTo().performClick()
    }

    @Before
    fun skipOnboarding() {
        composeRule.waitUntil(
            WAIT_MILLIS,
        ) { shows(hasText(text(R.string.hub_side_by_side))) || shows(hasText(text(R.string.welcome_skip))) }
        if (shows(hasText(text(R.string.welcome_skip)))) {
            tapText(R.string.welcome_skip)
            tapText(R.string.setup_skip)
            tapText(R.string.all_set_start)
            waitForText(R.string.hub_side_by_side)
        }
    }

    @Test
    fun aTemplateIsFilledInAndShown() {
        val reply =
            composeRule.activity.resources
                .getStringArray(R.array.placeholder_how_to_reply_options)
                .first()
        openFromHub(R.string.hub_use_template)
        tapText(R.string.template_explain_deaf_title)
        tap(hasText("how to reply"))
        tap(hasText(reply) and hasClickAction())
        tapText(R.string.fill_show)

        waitForText(R.string.show_hint)
        waitFor(hasText(reply, substring = true))
        tapIcon(R.string.close)
    }

    @Test
    fun transcribeStartsListeningThroughTheMicrophone() {
        openFromHub(R.string.hub_transcribe)

        waitForText(R.string.listen_waiting)
        tapIcon(R.string.listen_close)
        waitForText(R.string.hub_side_by_side)
    }

    @Test
    fun aSavedChatOpensAgainWithItsMessages() {
        openFromHub(R.string.hub_side_by_side)
        waitFor(hasSetTextAction())
        composeRule.onNode(hasSetTextAction()).performTextInput(MESSAGE)
        tapIcon(R.string.chat_send)
        waitFor(hasContentDescription(MESSAGE, substring = true))
        tapIcon(R.string.chat_end)
        tapText(R.string.chat_keep_confirm)

        openFromHub(R.string.hub_saved_chats)
        tap(hasText(MESSAGE, substring = true) and hasClickAction())
        waitFor(hasContentDescription(MESSAGE, substring = true) and !hasScrollAction())
        tapIcon(R.string.chat_end)
    }
}
