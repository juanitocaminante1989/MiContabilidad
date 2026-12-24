package com.micontabilidad.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue

/**
 * Sustituye el idioma del sistema por el elegido en la app, para que los recursos de Compose y los
 * componentes de Material lo usen.
 */
expect object LocalAppLocale {
    @Composable
    infix fun provides(language: String): ProvidedValue<*>
}

/** Ajusta los iconos de las barras del sistema al tema de la app (solo hace algo en Android). */
@Composable
expect fun SystemBarsAppearance(darkTheme: Boolean)

/** Permiso para mostrar notificaciones; [isSupported] indica si la plataforma tiene aviso diario. */
class NotificationPermission(
    val isSupported: Boolean,
    val isGranted: Boolean,
    val request: () -> Unit,
)

@Composable
expect fun rememberNotificationPermission(): NotificationPermission
