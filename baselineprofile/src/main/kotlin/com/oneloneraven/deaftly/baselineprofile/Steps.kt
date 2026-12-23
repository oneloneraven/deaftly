package com.oneloneraven.deaftly.baselineprofile

import androidx.annotation.StringRes
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until

private const val WAIT_MILLIS = 5_000L

// The first launch walks through the welcome, Setup and the all set screen, slowly on an emulator.
internal const val ONBOARDING_WAIT_MILLIS = 30_000L
internal const val CONFIRMATION_WAIT_MILLIS = 1_500L

internal val resources get() = InstrumentationRegistry.getInstrumentation().context.resources

internal fun label(
    @StringRes id: Int,
) = resources.getString(id)

internal fun MacrobenchmarkScope.waitFor(
    selector: BySelector,
    timeout: Long = WAIT_MILLIS,
) = checkNotNull(device.wait(Until.findObject(selector), timeout)) { "Never saw $selector" }

internal fun MacrobenchmarkScope.waitForText(
    @StringRes id: Int,
    timeout: Long = WAIT_MILLIS,
) {
    waitFor(By.text(label(id)), timeout)
}

internal fun MacrobenchmarkScope.tapText(
    @StringRes id: Int,
) = waitFor(By.text(label(id))).click()

internal fun MacrobenchmarkScope.tapIcon(
    @StringRes id: Int,
) = waitFor(By.desc(label(id))).click()

internal fun MacrobenchmarkScope.tapIfShown(
    @StringRes id: Int,
) {
    val button = By.text(label(id))
    try {
        device.findObject(button)?.click()
    } catch (_: StaleObjectException) {
        // It left between finding and tapping it, because an earlier tap worked.
    }
    // A second tap while it slides away can land on Android's Home button.
    device.wait(Until.gone(button), WAIT_MILLIS)
}

internal fun MacrobenchmarkScope.openFromHub(
    @StringRes id: Int,
) {
    val option = By.text(label(id))
    waitForHub()
    if (!device.hasObject(option)) device.findObject(By.scrollable(true))?.scrollUntil(Direction.DOWN, Until.hasObject(option))
    waitFor(option).click()
}

internal fun MacrobenchmarkScope.waitForHub() = waitForText(R.string.hub_side_by_side)

internal fun MacrobenchmarkScope.returnToHub() {
    val deadline = System.currentTimeMillis() + ONBOARDING_WAIT_MILLIS
    while (System.currentTimeMillis() < deadline && !device.hasObject(By.text(label(R.string.hub_side_by_side)))) {
        device.pressBack()
        device.wait(Until.hasObject(By.text(label(R.string.hub_side_by_side))), CONFIRMATION_WAIT_MILLIS)
    }
    waitForHub()
}
