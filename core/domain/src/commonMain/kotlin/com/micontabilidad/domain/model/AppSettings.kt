package com.micontabilidad.domain.model

enum class AppLanguage(val code: String) { SPANISH("es"), ENGLISH("en") }

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Preferencias de la app, comunes a todas las contabilidades. */
data class AppSettings(
    val language: AppLanguage = AppLanguage.SPANISH,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notificationsEnabled: Boolean = true,
)
