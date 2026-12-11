package com.micontabilidad.app

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.micontabilidad.app.navigation.MonthRoute
import com.micontabilidad.app.navigation.MovementEditorRoute
import com.micontabilidad.app.ui.editor.MovementEditorRoute as MovementEditorDestination
import com.micontabilidad.app.ui.month.MonthRoute as MonthDestination
import com.micontabilidad.app.ui.theme.AppTheme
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
                )
            }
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
