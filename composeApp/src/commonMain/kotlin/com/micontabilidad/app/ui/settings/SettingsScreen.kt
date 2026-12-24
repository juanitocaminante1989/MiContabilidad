package com.micontabilidad.app.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.platform.NotificationPermission
import com.micontabilidad.app.platform.rememberNotificationPermission
import com.micontabilidad.app.presentation.settings.SettingsViewModel
import com.micontabilidad.app.resources.*
import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.domain.model.AppSettings
import com.micontabilidad.domain.model.ThemeMode
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsRoute(onBack: () -> Unit, viewModel: SettingsViewModel = koinViewModel()) {
    val settings by viewModel.uiState.collectAsStateWithLifecycle()
    val permission = rememberNotificationPermission()
    SettingsScreen(
        settings = settings,
        permission = permission,
        onBack = onBack,
        onNotificationsChange = { enabled ->
            viewModel.onNotificationsChange(enabled)
            if (enabled && !permission.isGranted) permission.request()
        },
        onLanguageChange = viewModel::onLanguageChange,
        onThemeModeChange = viewModel::onThemeModeChange,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    permission: NotificationPermission,
    onBack: () -> Unit,
    onNotificationsChange: (Boolean) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(Res.string.settings_notifications))
            Row(
                Modifier.fillMaxWidth()
                    .toggleable(
                        value = settings.notificationsEnabled && permission.isSupported,
                        enabled = permission.isSupported,
                        role = Role.Switch,
                        onValueChange = onNotificationsChange,
                    )
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(Res.string.settings_daily_reminder), Modifier.weight(1f).padding(end = 16.dp))
                Switch(
                    checked = settings.notificationsEnabled && permission.isSupported,
                    onCheckedChange = null,
                    enabled = permission.isSupported,
                )
            }
            val notice = when {
                !permission.isSupported -> Res.string.settings_notifications_unsupported
                settings.notificationsEnabled && !permission.isGranted -> Res.string.settings_notifications_denied
                else -> null
            }
            notice?.let {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SectionTitle(stringResource(Res.string.settings_language))
            // Cada idioma se muestra con su propio nombre, para reconocerlo desde cualquiera.
            Option("Español", settings.language == AppLanguage.SPANISH) { onLanguageChange(AppLanguage.SPANISH) }
            Option("English", settings.language == AppLanguage.ENGLISH) { onLanguageChange(AppLanguage.ENGLISH) }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            SectionTitle(stringResource(Res.string.settings_theme))
            ThemeMode.entries.forEach { mode ->
                val label = when (mode) {
                    ThemeMode.SYSTEM -> Res.string.theme_system
                    ThemeMode.LIGHT -> Res.string.theme_light
                    ThemeMode.DARK -> Res.string.theme_dark
                }
                Option(stringResource(label), settings.themeMode == mode) { onThemeModeChange(mode) }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun Option(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, Modifier.padding(start = 16.dp))
    }
}
