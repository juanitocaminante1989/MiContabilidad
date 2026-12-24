package com.micontabilidad.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

actual object LocalAppLocale {
    private val local = staticCompositionLocalOf { Locale.getDefault().language }

    @Composable
    actual infix fun provides(language: String): ProvidedValue<*> {
        Locale.setDefault(Locale.forLanguageTag(language))
        return local.provides(language)
    }
}

@Composable
actual fun SystemBarsAppearance(darkTheme: Boolean) = Unit

@Composable
actual fun rememberNotificationPermission() = NotificationPermission(isSupported = false, isGranted = false) {}
