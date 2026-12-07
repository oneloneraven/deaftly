package com.oneloneraven.deaftly.ui.components

import android.content.ActivityNotFoundException
import androidx.compose.ui.platform.UriHandler
import org.junit.Test
import kotlin.test.assertEquals

private const val LINK = "https://deaftly.com/"

class ExternalLinksTest {
    private val unavailable = mutableListOf<String>()

    private fun browser(opens: Boolean) =
        object : UriHandler {
            val opened = mutableListOf<String>()

            override fun openUri(uri: String) {
                if (!opens) throw ActivityNotFoundException()
                opened += uri
            }
        }

    @Test
    fun opensTheLinkInTheBrowser() {
        val browser = browser(opens = true)
        ExternalLinks(browser) { unavailable += it }.openUri(LINK)

        assertEquals(listOf(LINK), browser.opened)
        assertEquals(emptyList(), unavailable)
    }

    @Test
    fun handsTheLinkOnWhenNoBrowserCanOpenIt() {
        ExternalLinks(browser(opens = false)) { unavailable += it }.openUri(LINK)

        assertEquals(listOf(LINK), unavailable)
    }
}
