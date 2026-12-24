package com.micontabilidad.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import platform.Foundation.NSUserDefaults

actual object LocalAppLocale {
    private val local = staticCompositionLocalOf { "es" }

    @Composable
    actual infix fun provides(language: String): ProvidedValue<*> {
        NSUserDefaults.standardUserDefaults.setObject(listOf(language), "AppleLanguages")
        return local.provides(language)
    }
}

@Composable
actual fun SystemBarsAppearance(darkTheme: Boolean) = Unit

@Composable
actual fun rememberNotificationPermission() = NotificationPermission(isSupported = false, isGranted = false) {}
