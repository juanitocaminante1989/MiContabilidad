package com.micontabilidad.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.micontabilidad.app.navigation.AssistantRoute
import com.micontabilidad.app.navigation.CategoriesRoute
import com.micontabilidad.app.navigation.LedgersRoute
import com.micontabilidad.app.navigation.MonthRoute
import com.micontabilidad.app.navigation.MovementEditorRoute
import com.micontabilidad.app.navigation.SettingsRoute
import com.micontabilidad.app.navigation.StatsRoute
import com.micontabilidad.app.navigation.TransferRoute
import com.micontabilidad.app.platform.LocalAppLocale
import com.micontabilidad.app.platform.SystemBarsAppearance
import com.micontabilidad.app.ui.assistant.AssistantRoute as AssistantDestination
import com.micontabilidad.app.ui.categories.CategoriesRoute as CategoriesDestination
import com.micontabilidad.app.ui.editor.MovementEditorRoute as MovementEditorDestination
import com.micontabilidad.app.ui.ledgers.LedgersRoute as LedgersDestination
import com.micontabilidad.app.ui.month.MonthRoute as MonthDestination
import com.micontabilidad.app.ui.settings.SettingsRoute as SettingsDestination
import com.micontabilidad.app.ui.stats.StatsRoute as StatsDestination
import com.micontabilidad.app.ui.theme.AppTheme
import com.micontabilidad.app.ui.theme.LocalAppLanguage
import com.micontabilidad.app.ui.transfer.TransferRoute as TransferDestination
import com.micontabilidad.domain.model.AppSettings
import com.micontabilidad.domain.model.ThemeMode
import com.micontabilidad.domain.usecase.ObserveAppSettingsUseCase
import kotlinx.datetime.LocalDate
import org.koin.compose.koinInject

@Composable
fun App() {
    val observeSettings = koinInject<ObserveAppSettingsUseCase>()
    val settingsFlow = remember(observeSettings) { observeSettings() }
    val settings: AppSettings? by settingsFlow.collectAsStateWithLifecycle(null)
    // Fuera de `key(language)`: cambiar de idioma no debe perder la pantalla en la que se está.
    val navController = rememberNavController()
    // Hasta conocer las preferencias no se dibuja nada, para no mostrar un instante otro tema o idioma.
    val current = settings ?: return

    val darkTheme = when (current.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    SystemBarsAppearance(darkTheme)
    CompositionLocalProvider(
        LocalAppLocale provides current.language.code,
        LocalAppLanguage provides current.language,
    ) {
        key(current.language) {
            AppTheme(darkTheme) {
                NavHost(navController = navController, startDestination = LedgersRoute) {
                    composable<LedgersRoute> {
                        LedgersDestination(
                            onOpenLedger = { navController.navigate(MonthRoute(it)) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                        )
                    }
                    composable<SettingsRoute> { SettingsDestination(onBack = { navController.popBackStack() }) }
                    composable<MonthRoute> { entry ->
                        val id = entry.toRoute<MonthRoute>().ledgerId
                        MonthDestination(
                            ledgerId = id,
                            onBack = { navController.popBackStack(LedgersRoute, inclusive = false) },
                            onAddMovement = { date ->
                                navController.navigate(MovementEditorRoute(id, date = date?.toString()))
                            },
                            onOpenMovement = { navController.navigate(MovementEditorRoute(id, movementId = it)) },
                            onOpenCategories = { navController.navigate(CategoriesRoute(id)) },
                            onOpenStats = { navController.navigate(StatsRoute(id)) },
                            onOpenTransfer = { navController.navigate(TransferRoute(id)) },
                            onOpenAssistant = { navController.navigate(AssistantRoute(id)) },
                        )
                    }
                    composable<CategoriesRoute> { entry ->
                        CategoriesDestination(entry.toRoute<CategoriesRoute>().ledgerId, navController::back)
                    }
                    composable<StatsRoute> { entry ->
                        StatsDestination(entry.toRoute<StatsRoute>().ledgerId, navController::back)
                    }
                    composable<TransferRoute> { entry ->
                        TransferDestination(entry.toRoute<TransferRoute>().ledgerId, navController::back)
                    }
                    composable<AssistantRoute> { entry ->
                        AssistantDestination(entry.toRoute<AssistantRoute>().ledgerId, navController::back)
                    }
                    composable<MovementEditorRoute> { entry: NavBackStackEntry ->
                        val route = entry.toRoute<MovementEditorRoute>()
                        MovementEditorDestination(
                            ledgerId = route.ledgerId,
                            movementId = route.movementId,
                            initialDate = route.date?.let(LocalDate::parse),
                            onClose = navController::back,
                        )
                    }
                }
            }
        }
    }
}

private fun androidx.navigation.NavHostController.back() {
    popBackStack()
}
