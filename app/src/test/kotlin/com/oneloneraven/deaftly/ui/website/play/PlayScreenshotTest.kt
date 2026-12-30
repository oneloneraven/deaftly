package com.oneloneraven.deaftly.ui.website.play

import com.oneloneraven.deaftly.ui.hub.HubScreen
import com.oneloneraven.deaftly.ui.website.WebsiteScreenshotTest
import org.junit.Test
import org.robolectric.annotation.Config

private class PlayScene(
    val file: String,
    val dark: Boolean,
)

private val PLAY_SCENES =
    mapOf(
        "hub" to PlayScene("1_hub", dark = true),
        "show" to PlayScene("2_show", dark = false),
        "fill" to PlayScene("3_fill", dark = true),
        "faceToFace" to PlayScene("4_face-to-face", dark = false),
        "sideBySide" to PlayScene("5_side-by-side", dark = true),
        "transcribe" to PlayScene("6_transcribe", dark = false),
    )

@Config(qualifiers = "en-rGB-w360dp-h640dp-xxhdpi")
class PlayScreenshotTest : WebsiteScreenshotTest() {
    override val darkTheme get() = PLAY_SCENES[testName.methodName]?.dark ?: false

    override fun captureName(method: String) = PLAY_SCENES[method]?.file

    @Test
    override fun hub() = shot { HubScreen(onNavigate = {}, showWelcome = false, showSupport = false) }
}
