package com.oneloneraven.deaftly.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By

val TARGET_PACKAGE: String
    get() = requireNotNull(InstrumentationRegistry.getArguments().getString("targetAppId")) { "targetAppId was not passed to the runner" }

private const val POLL_MILLIS = 100L

fun MacrobenchmarkScope.waitForHome() {
    val deadline = System.currentTimeMillis() + ONBOARDING_WAIT_MILLIS
    while (System.currentTimeMillis() < deadline && !device.hasObject(By.text(label(R.string.hub_side_by_side)))) {
        tapIfShown(R.string.welcome_skip)
        tapIfShown(R.string.setup_skip)
        tapIfShown(R.string.all_set_start)
        Thread.sleep(POLL_MILLIS)
    }
    waitForHub()
}

fun MacrobenchmarkScope.resetAppData() {
    device.executeShellCommand("pm clear $TARGET_PACKAGE")
}

fun MacrobenchmarkScope.openHome() {
    pressHome()
    startActivityAndWait()
    waitForHome()
}

fun MacrobenchmarkScope.closeAsAndroidDoes() {
    pressHome()
    val deadline = System.currentTimeMillis() + ONBOARDING_WAIT_MILLIS
    while (isRunning() && System.currentTimeMillis() < deadline) {
        device.executeShellCommand("am kill $TARGET_PACKAGE")
        Thread.sleep(POLL_MILLIS)
    }
    check(!isRunning()) { "Android didn't close the app" }
}

private fun MacrobenchmarkScope.isRunning() = device.executeShellCommand("pidof $TARGET_PACKAGE").isNotBlank()

fun MacrobenchmarkScope.carryOn() {
    startActivityAndWait()
    waitForText(R.string.unfinished_title)
    tapText(R.string.unfinished_carry_on)
}
