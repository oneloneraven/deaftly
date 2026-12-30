package com.oneloneraven.deaftly.ui.website.marketing

import com.oneloneraven.deaftly.ui.website.WebsiteScreenshotTest

class DarkWebsiteScreenshotTest : WebsiteScreenshotTest() {
    override val darkTheme = true

    override fun captureName(method: String) = "website-dark-${screenName(method)}"
}
