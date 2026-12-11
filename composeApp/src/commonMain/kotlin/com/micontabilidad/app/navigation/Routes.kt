package com.micontabilidad.app.navigation

import kotlinx.serialization.Serializable

@Serializable
data object MonthRoute

/**
 * @param movementId movimiento a editar o `null` para crear uno nuevo.
 * @param date fecha ISO propuesta para el alta (normalmente dentro del mes visible).
 */
@Serializable
data class MovementEditorRoute(
    val movementId: Long? = null,
    val date: String? = null,
)
