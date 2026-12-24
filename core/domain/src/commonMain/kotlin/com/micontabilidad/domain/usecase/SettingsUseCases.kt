package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.domain.model.AppSettings
import com.micontabilidad.domain.model.ThemeMode
import com.micontabilidad.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

private const val LANGUAGE_KEY = "app_language"
private const val THEME_KEY = "app_theme"
private const val NOTIFICATIONS_KEY = "app_notifications"

/** Preferencias guardadas; un valor ausente o desconocido toma el de [AppSettings]. */
class ObserveAppSettingsUseCase(private val settings: SettingsRepository) {
    operator fun invoke(): Flow<AppSettings> = combine(
        settings.observe(LANGUAGE_KEY),
        settings.observe(THEME_KEY),
        settings.observe(NOTIFICATIONS_KEY),
    ) { language, theme, notifications ->
        val default = AppSettings()
        AppSettings(
            language = AppLanguage.entries.firstOrNull { it.code == language } ?: default.language,
            themeMode = ThemeMode.entries.firstOrNull { it.name == theme } ?: default.themeMode,
            notificationsEnabled = notifications?.toBooleanStrictOrNull() ?: default.notificationsEnabled,
        )
    }
}

class SetLanguageUseCase(private val settings: SettingsRepository) {
    suspend operator fun invoke(language: AppLanguage) = settings.put(LANGUAGE_KEY, language.code)
}

class SetThemeModeUseCase(private val settings: SettingsRepository) {
    suspend operator fun invoke(mode: ThemeMode) = settings.put(THEME_KEY, mode.name)
}

class SetNotificationsEnabledUseCase(private val settings: SettingsRepository) {
    suspend operator fun invoke(enabled: Boolean) = settings.put(NOTIFICATIONS_KEY, enabled.toString())
}
