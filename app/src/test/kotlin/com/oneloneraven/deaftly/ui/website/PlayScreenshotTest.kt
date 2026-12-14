package com.oneloneraven.deaftly.ui.website

import com.oneloneraven.deaftly.ui.hub.HubScreen
import org.junit.Test
import org.robolectric.annotation.Config

@Config(qualifiers = "en-rGB-w360dp-h640dp-xxhdpi")
class PlayScreenshotTest : WebsiteScreenshotTest() {
    @Test
    override fun hub() = shot { HubScreen(onNavigate = {}, showWelcome = false, showSupport = false) }
}
