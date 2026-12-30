package com.oneloneraven.deaftly.ui.website

class DarkWebsiteScreenshotTest : WebsiteScreenshotTest() {
    override val darkTheme = true

    override fun captureName(method: String) = "website-dark-${screenName(method)}"
}
