package com.oneloneraven.deaftly.baselineprofile

import androidx.annotation.StringRes
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.Until

val TARGET_PACKAGE: String
    get() = requireNotNull(InstrumentationRegistry.getArguments().getString("targetAppId")) { "targetAppId was not passed to the runner" }

private const val WAIT_MILLIS = 5_000L

// The first launch walks through the welcome, Setup and the all set screen, slowly on an emulator.
private const val ONBOARDING_WAIT_MILLIS = 30_000L

// Loading the speech model takes far longer than drawing a screen.
private const val SPEECH_WAIT_MILLIS = 60_000L
private const val POLL_MILLIS = 100L
private const val CONFIRMATION_WAIT_MILLIS = 1_500L
private const val IMMERSIVE_CONFIRMATION = "Got it"
private const val PLACEHOLDER_LABEL = "how to reply"

private val resources get() = InstrumentationRegistry.getInstrumentation().context.resources

private fun label(
    @StringRes id: Int,
) = resources.getString(id)

private fun MacrobenchmarkScope.waitFor(
    selector: BySelector,
    timeout: Long = WAIT_MILLIS,
) = checkNotNull(device.wait(Until.findObject(selector), timeout)) { "Never saw $selector" }

private fun MacrobenchmarkScope.waitForText(
    @StringRes id: Int,
    timeout: Long = WAIT_MILLIS,
) {
    waitFor(By.text(label(id)), timeout)
}

private fun MacrobenchmarkScope.tapText(
    @StringRes id: Int,
) = waitFor(By.text(label(id))).click()

private fun MacrobenchmarkScope.tapIcon(
    @StringRes id: Int,
) = waitFor(By.desc(label(id))).click()

// A button can leave the screen between finding and tapping it; it's gone because an earlier tap worked.
private fun MacrobenchmarkScope.tapIfShown(
    @StringRes id: Int,
) {
    try {
        device.findObject(By.text(label(id)))?.click()
    } catch (_: StaleObjectException) {
    }
}

private fun MacrobenchmarkScope.openFromHub(
    @StringRes id: Int,
) {
    val option = By.text(label(id))
    waitForHub()
    if (!device.hasObject(option)) device.findObject(By.scrollable(true))?.scrollUntil(Direction.DOWN, Until.hasObject(option))
    waitFor(option).click()
}

fun MacrobenchmarkScope.waitForHub() = waitForText(R.string.hub_side_by_side)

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

fun MacrobenchmarkScope.openTemplateAndShow() {
    openFromHub(R.string.hub_use_template)
    tapText(R.string.template_explain_deaf_title)
    waitFor(By.text(PLACEHOLDER_LABEL)).click()
    waitFor(By.text(resources.getStringArray(R.array.placeholder_how_to_reply_options).first())).click()
    waitFor(By.text(label(R.string.fill_show)).enabled(true)).click()
    device.wait(Until.findObject(By.text(IMMERSIVE_CONFIRMATION)), CONFIRMATION_WAIT_MILLIS)?.click()
    waitForText(R.string.show_hint)
    tapIcon(R.string.close)
    returnToHub()
}

fun MacrobenchmarkScope.openTranscribe() {
    device.executeShellCommand("pm grant $TARGET_PACKAGE android.permission.RECORD_AUDIO")
    openFromHub(R.string.hub_transcribe)
    waitForText(R.string.listen_waiting, SPEECH_WAIT_MILLIS)
    tapIcon(R.string.listen_close)
    waitForHub()
}

fun MacrobenchmarkScope.openChat() {
    openFromHub(R.string.hub_side_by_side)
    waitForText(R.string.chat_empty)
}

fun MacrobenchmarkScope.openFaceToFace() {
    openFromHub(R.string.hub_face_to_face)
    waitForText(R.string.chat_composer_hint)
    returnToHub()
}

fun MacrobenchmarkScope.sendMessage(message: String) {
    waitFor(By.clazz("android.widget.EditText")).text = message
    tapIcon(R.string.chat_send)
    waitForMessage(message)
}

fun MacrobenchmarkScope.waitForMessage(message: String) {
    waitFor(By.descContains(message))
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

fun MacrobenchmarkScope.carryOn() {
    startActivityAndWait()
    waitForText(R.string.unfinished_title)
    tapText(R.string.unfinished_carry_on)
}

private fun MacrobenchmarkScope.isRunning() = device.executeShellCommand("pidof $TARGET_PACKAGE").isNotBlank()

private fun MacrobenchmarkScope.returnToHub() {
    val deadline = System.currentTimeMillis() + ONBOARDING_WAIT_MILLIS
    while (System.currentTimeMillis() < deadline && !device.hasObject(By.text(label(R.string.hub_side_by_side)))) {
        device.pressBack()
        device.wait(Until.hasObject(By.text(label(R.string.hub_side_by_side))), CONFIRMATION_WAIT_MILLIS)
    }
    waitForHub()
}
