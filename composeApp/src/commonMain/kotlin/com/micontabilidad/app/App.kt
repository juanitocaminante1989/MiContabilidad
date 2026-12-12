package com.micontabilidad.app

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.micontabilidad.app.navigation.AssistantRoute
import com.micontabilidad.app.navigation.CategoriesRoute
import com.micontabilidad.app.navigation.MonthRoute
import com.micontabilidad.app.navigation.MovementEditorRoute
import com.micontabilidad.app.navigation.StatsRoute
import com.micontabilidad.app.navigation.TransferRoute
import com.micontabilidad.app.ui.assistant.AssistantRoute as AssistantDestination
import com.micontabilidad.app.ui.categories.CategoriesRoute as CategoriesDestination
import com.micontabilidad.app.ui.editor.MovementEditorRoute as MovementEditorDestination
import com.micontabilidad.app.ui.month.MonthRoute as MonthDestination
import com.micontabilidad.app.ui.stats.StatsRoute as StatsDestination
import com.micontabilidad.app.ui.theme.AppTheme
import com.micontabilidad.app.ui.transfer.TransferRoute as TransferDestination
import kotlinx.datetime.LocalDate

@Composable
fun App() {
    AppTheme {
        val navController = rememberNavController()
        NavHost(navController = navController, startDestination = MonthRoute) {
            composable<MonthRoute> {
                MonthDestination(
                    onAddMovement = { date -> navController.navigate(MovementEditorRoute(date = date?.toString())) },
                    onOpenMovement = { id -> navController.navigate(MovementEditorRoute(movementId = id)) },
                    onOpenCategories = { navController.navigate(CategoriesRoute) },
                    onOpenStats = { navController.navigate(StatsRoute) },
                    onOpenTransfer = { navController.navigate(TransferRoute) },
                    onOpenAssistant = { navController.navigate(AssistantRoute) },
                )
            }
            composable<CategoriesRoute> { CategoriesDestination(onBack = { navController.popBackStack() }) }
            composable<StatsRoute> { StatsDestination(onBack = { navController.popBackStack() }) }
            composable<TransferRoute> { TransferDestination(onBack = { navController.popBackStack() }) }
            composable<AssistantRoute> { AssistantDestination(onBack = { navController.popBackStack() }) }
            composable<MovementEditorRoute> { entry ->
                val route = entry.toRoute<MovementEditorRoute>()
                MovementEditorDestination(
                    movementId = route.movementId,
                    initialDate = route.date?.let(LocalDate::parse),
                    onClose = { navController.popBackStack() },
                )
            }
        }
    }
}
