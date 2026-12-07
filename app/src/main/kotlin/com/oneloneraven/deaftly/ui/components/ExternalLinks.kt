package com.oneloneraven.deaftly.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import kotlinx.coroutines.launch

internal class ExternalLinks(
    private val browser: UriHandler,
    private val onNoBrowser: (String) -> Unit,
) : UriHandler {
    override fun openUri(uri: String) {
        try {
            browser.openUri(uri)
        } catch (ignored: ActivityNotFoundException) {
            onNoBrowser(uri)
        }
    }
}

@Composable
fun rememberExternalLinks(): UriHandler {
    val browser = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    return remember(browser, clipboard, scope) {
        ExternalLinks(browser) { uri -> scope.launch { clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(null, uri))) } }
    }
}
