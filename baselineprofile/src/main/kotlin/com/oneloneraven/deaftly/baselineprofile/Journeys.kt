package com.oneloneraven.deaftly.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

val TARGET_PACKAGE: String
    get() = requireNotNull(InstrumentationRegistry.getArguments().getString("targetAppId")) { "targetAppId was not passed to the runner" }

private const val WAIT_MILLIS = 5_000L

// First launch walks through the welcome, Setup and the all set screen's exit.
private const val ONBOARDING_WAIT_MILLIS = 20_000L
private const val TEMPLATE_TITLE = "Explain I'm deaf"
private const val POLL_MILLIS = 100L
private const val SKIP_WELCOME_LABEL = "Skip"
private const val SKIP_SETUP_LABEL = "Skip for now"
private const val ALL_SET_START_LABEL = "Start"
private const val CONFIRMATION_WAIT_MILLIS = 1_500L
private const val IMMERSIVE_CONFIRMATION = "Got it"
private const val PLACEHOLDER_LABEL = "how to reply"
private const val CHOICE_LABEL = "type on my phone"
private const val SHOW_LABEL = "Show"
private const val CLOSE_SHOW_DESCRIPTION = "Close show mode"
private const val SIDE_BY_SIDE_LABEL = "Side by side"
private const val USE_TEMPLATE_LABEL = "Use a template"
private const val TEMPLATES_HOME_LABEL = "Home"
private const val EMPTY_CHAT_LABEL = "No messages yet"
private const val FACE_TO_FACE_LABEL = "Face to face"
private const val FACE_TO_FACE_HINT = "Type to the person opposite\u2026"

private fun MacrobenchmarkScope.waitForText(text: String) {
    check(device.wait(Until.hasObject(By.text(text)), WAIT_MILLIS)) { "Never saw \"$text\"" }
}

fun MacrobenchmarkScope.waitForHome() {
    val deadline = System.currentTimeMillis() + ONBOARDING_WAIT_MILLIS
    while (System.currentTimeMillis() < deadline && !device.hasObject(By.text(SIDE_BY_SIDE_LABEL))) {
        device.findObject(By.text(SKIP_WELCOME_LABEL))?.click()
        device.findObject(By.text(SKIP_SETUP_LABEL))?.click()
        device.findObject(By.text(ALL_SET_START_LABEL))?.click()
        Thread.sleep(POLL_MILLIS)
    }
    waitForText(SIDE_BY_SIDE_LABEL)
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
    device.findObject(By.text(USE_TEMPLATE_LABEL)).click()
    waitForText(TEMPLATE_TITLE)
    device.findObject(By.text(TEMPLATE_TITLE)).click()
    waitForText(SHOW_LABEL)
    device.findObject(By.text(PLACEHOLDER_LABEL)).click()
    waitForText(CHOICE_LABEL)
    device.findObject(By.text(CHOICE_LABEL)).click()
    device.wait(Until.hasObject(By.text(SHOW_LABEL).enabled(true)), WAIT_MILLIS)
    device.findObject(By.text(SHOW_LABEL)).click()
    device.wait(Until.findObject(By.text(IMMERSIVE_CONFIRMATION)), CONFIRMATION_WAIT_MILLIS)?.click()
    check(device.wait(Until.hasObject(By.desc(CLOSE_SHOW_DESCRIPTION)), WAIT_MILLIS)) { "Show mode never opened" }
    device.findObject(By.desc(CLOSE_SHOW_DESCRIPTION)).click()
    device.wait(Until.hasObject(By.text(SHOW_LABEL)), WAIT_MILLIS)
    device.pressBack()
    waitForText(TEMPLATES_HOME_LABEL)
    device.findObject(By.text(TEMPLATES_HOME_LABEL)).click()
    waitForText(SIDE_BY_SIDE_LABEL)
}

fun MacrobenchmarkScope.openChat() {
    device.findObject(By.text(SIDE_BY_SIDE_LABEL)).click()
    waitForText(EMPTY_CHAT_LABEL)
}

fun MacrobenchmarkScope.openFaceToFace() {
    device.findObject(By.text(FACE_TO_FACE_LABEL)).click()
    waitForText(FACE_TO_FACE_HINT)
    device.pressBack()
    waitForText(SIDE_BY_SIDE_LABEL)
}
