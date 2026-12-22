package com.oneloneraven.deaftly

import android.os.Bundle
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.oneloneraven.deaftly.navigation.AppShortcut
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val LOAD_TIMEOUT_MILLIS = 10_000L

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "en-rGB-w390dp-h800dp")
class MainActivityShortcutTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun aShortcutStillOpensWhenTheActivityIsRecreatedBeforeItIsHandled() {
        val app = ApplicationProvider.getApplicationContext<DeaftlyApplication>()
        runBlocking { app.container.settingsRepository.setFirstRunDone() }
        val intent = AppShortcut.FaceToFace.intent(app)
        val saved = Bundle()
        Robolectric
            .buildActivity(MainActivity::class.java, intent)
            .create()
            .saveInstanceState(saved)
            .destroy()

        Robolectric.buildActivity(MainActivity::class.java, intent).setup(saved).use {
            composeRule.waitUntil(LOAD_TIMEOUT_MILLIS) {
                composeRule.onAllNodesWithContentDescription(app.getString(R.string.f2f_close)).fetchSemanticsNodes().isNotEmpty()
            }
        }
    }
}
