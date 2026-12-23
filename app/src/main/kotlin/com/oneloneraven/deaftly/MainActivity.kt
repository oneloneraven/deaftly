package com.oneloneraven.deaftly

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.oneloneraven.deaftly.navigation.AppNavigation
import com.oneloneraven.deaftly.navigation.AppShortcut
import com.oneloneraven.deaftly.ui.show.LocalVolumeKeys
import com.oneloneraven.deaftly.ui.show.VolumeKeys
import com.oneloneraven.deaftly.ui.theme.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private var shortcut by mutableStateOf<AppShortcut?>(null)
    private val volumeKeys = VolumeKeys()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        lifecycleScope.launch(Dispatchers.Default) { AppShortcut.publish(applicationContext) }
        shortcut = if (savedInstanceState == null) AppShortcut.from(intent) else AppShortcut.from(savedInstanceState)
        val container = (application as DeaftlyApplication).container
        container.startReadingChats()
        if (savedInstanceState == null) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val highContrastFlow = container.settingsRepository.appearance.map { it.highContrast }
        val rotateFlow = container.settingsRepository.appearance.map { it.rotateWithPhone }
        setContent {
            val highContrast by highContrastFlow.collectAsStateWithLifecycle(initialValue = null)
            val rotate by rotateFlow.collectAsStateWithLifecycle(initialValue = null)
            LaunchedEffect(rotate) {
                rotate?.let {
                    requestedOrientation =
                        if (it) ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
            }
            highContrast?.let { contrast ->
                AppTheme(highContrast = contrast) {
                    CompositionLocalProvider(LocalVolumeKeys provides volumeKeys) {
                        AppNavigation(container, shortcut?.route, onShortcutHandled = { shortcut = null })
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        shortcut?.saveTo(outState)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean = volumeKeys.handle(event) || super.dispatchKeyEvent(event)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        AppShortcut.from(intent)?.let { shortcut = it }
    }
}
