package com.micontabilidad.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.domain.model.AppSettings
import com.micontabilidad.domain.model.ThemeMode
import com.micontabilidad.domain.usecase.ObserveAppSettingsUseCase
import com.micontabilidad.domain.usecase.SetLanguageUseCase
import com.micontabilidad.domain.usecase.SetNotificationsEnabledUseCase
import com.micontabilidad.domain.usecase.SetThemeModeUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Ajustes de la app: notificaciones, idioma y tema. */
class SettingsViewModel(
    observeSettings: ObserveAppSettingsUseCase,
    private val setLanguage: SetLanguageUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    private val setNotificationsEnabled: SetNotificationsEnabledUseCase,
) : ViewModel() {

    val uiState: StateFlow<AppSettings> = observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppSettings())

    fun onLanguageChange(language: AppLanguage) {
        viewModelScope.launch { setLanguage(language) }
    }

    fun onThemeModeChange(mode: ThemeMode) {
        viewModelScope.launch { setThemeMode(mode) }
    }

    fun onNotificationsChange(enabled: Boolean) {
        viewModelScope.launch { setNotificationsEnabled(enabled) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
