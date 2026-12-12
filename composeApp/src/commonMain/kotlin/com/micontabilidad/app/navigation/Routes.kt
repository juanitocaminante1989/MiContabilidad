package com.micontabilidad.app.navigation

import kotlinx.serialization.Serializable

@Serializable
data object MonthRoute

@Serializable
data object CategoriesRoute

@Serializable
data object StatsRoute

@Serializable
data object TransferRoute

@Serializable
data object AssistantRoute

/**
 * @param movementId movimiento a editar o `null` para crear uno nuevo.
 * @param date fecha ISO propuesta para el alta (normalmente dentro del mes visible).
 */
@Serializable
data class MovementEditorRoute(
    val movementId: Long? = null,
    val date: String? = null,
)
