package com.oneloneraven.deaftly.core.settings

public data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val hubWelcomeHidden: Boolean = false,
    val highContrast: Boolean = false,
    val rotateWithPhone: Boolean = false,
)
