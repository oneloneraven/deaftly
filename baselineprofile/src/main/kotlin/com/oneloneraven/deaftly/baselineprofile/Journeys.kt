package com.oneloneraven.deaftly.baselineprofile

import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until

// Loading the speech model takes far longer than drawing a screen.
private const val SPEECH_WAIT_MILLIS = 60_000L
private const val IMMERSIVE_CONFIRMATION = "Got it"
private const val PLACEHOLDER_LABEL = "how to reply"

fun MacrobenchmarkScope.openTemplateAndShow() {
    openFromHub(R.string.hub_use_template)
    tapText(R.string.template_explain_deaf_title)
    waitFor(By.text(PLACEHOLDER_LABEL)).click()
    waitFor(By.text(resources.getStringArray(R.array.placeholder_how_to_reply_options).first())).click()
    waitFor(By.text(label(R.string.fill_show)).enabled(true)).click()
    device.wait(Until.findObject(By.text(IMMERSIVE_CONFIRMATION)), CONFIRMATION_WAIT_MILLIS)?.click()
    waitForText(R.string.show_hint)
    tapIcon(R.string.close)
    waitForHub()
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
    tapIcon(R.string.f2f_close)
    waitForHub()
}

fun MacrobenchmarkScope.sendMessage(message: String) {
    waitFor(By.clazz("android.widget.EditText")).text = message
    tapIcon(R.string.chat_send)
    waitForMessage(message)
}

fun MacrobenchmarkScope.waitForMessage(message: String) {
    waitFor(By.descContains(message))
}
