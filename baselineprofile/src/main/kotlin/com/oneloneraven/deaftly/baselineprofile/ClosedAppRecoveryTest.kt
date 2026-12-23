package com.oneloneraven.deaftly.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClosedAppRecoveryTest {
    @Test
    fun aConversationComesBackAfterAndroidClosesTheApp() {
        with(MacrobenchmarkScope(TARGET_PACKAGE, launchWithClearTask = true)) {
            resetAppData()
            openHome()
            openChat()
            sendMessage(MESSAGE)
            closeAsAndroidDoes()

            carryOn()

            waitForMessage(MESSAGE)
            resetAppData()
        }
    }

    private companion object {
        const val MESSAGE = "Is this seat taken?"
    }
}
