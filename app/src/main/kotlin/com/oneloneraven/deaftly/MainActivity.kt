package com.oneloneraven.deaftly

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oneloneraven.deaftly.navigation.AppNavigation
import com.oneloneraven.deaftly.navigation.AppShortcut
import com.oneloneraven.deaftly.ui.show.LocalVolumeKeys
import com.oneloneraven.deaftly.ui.show.VolumeKeys
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

class MainActivity : AppCompatActivity() {
    private var shortcut by mutableStateOf<AppShortcut?>(null)
    private val volumeKeys = VolumeKeys()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppShortcut.publish(this)
        if (savedInstanceState == null) shortcut = AppShortcut.from(intent)
        val container = (application as DeaftlyApplication).container
        container.startReadingSavedChats()
        val appearance = container.settingsRepository.appearance
        val storedHighContrast = runBlocking { appearance.first().highContrast }
        setContent {
            val highContrast by remember { appearance.map { it.highContrast } }.collectAsStateWithLifecycle(storedHighContrast)
            AppTheme(highContrast = highContrast) {
                CompositionLocalProvider(LocalVolumeKeys provides volumeKeys) {
                    AppNavigation(container, shortcut?.route, onShortcutHandled = { shortcut = null })
                }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = volumeKeys.handle(event) || super.dispatchKeyEvent(event)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        AppShortcut.from(intent)?.let { shortcut = it }
    }
}
