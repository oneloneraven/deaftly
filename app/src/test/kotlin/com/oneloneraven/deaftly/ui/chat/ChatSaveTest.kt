package com.oneloneraven.deaftly.ui.chat

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.ui.accessibleComposeRule
import com.oneloneraven.deaftly.ui.conversation.ChatSave
import com.oneloneraven.deaftly.ui.conversation.KeepChatDialog
import com.oneloneraven.deaftly.ui.conversation.SaveProgress
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.CompletableDeferred
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.test.assertEquals

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "en-rGB-w390dp-h844dp")
class ChatSaveTest {
    @get:Rule
    val composeRule = accessibleComposeRule()

    private val written = CompletableDeferred<Boolean>()
    private var saves = 0
    private var ended = 0
    private val save =
        ChatSave(testWriteScope) {
            saves++
            written.await()
        }

    @Test
    fun startingAgainWhileSavingDoesNothing() {
        save.start()
        save.start()
        written.complete(true)
        save.start()

        assertEquals(1, saves)
        assertEquals(SaveProgress.Saved, save.progress.value)
    }

    @Test
    fun aFailedSaveCanBeTriedAgain() {
        save.start()
        written.complete(false)
        assertEquals(SaveProgress.Failed, save.progress.value)

        save.start()

        assertEquals(2, saves)
    }

    @Test
    fun theDialogWaitsForTheSaveAndSurvivesBeingRecreated() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            AppTheme { KeepChatDialog(save, onEnd = { ended++ }, onKeepChatting = {}) }
        }
        composeRule.onNodeWithText("Save chat").performClick()
        restoration.emulateSavedInstanceStateRestore()

        listOf("Save chat", "Delete", "Keep chatting").forEach { composeRule.onNodeWithText(it).assertIsNotEnabled() }
        assertEquals(0, ended)

        written.complete(true)
        composeRule.waitForIdle()

        assertEquals(1, saves)
        assertEquals(1, ended)
    }
}
