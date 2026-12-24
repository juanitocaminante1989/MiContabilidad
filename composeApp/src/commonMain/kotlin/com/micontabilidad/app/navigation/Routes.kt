package com.micontabilidad.app.navigation

import kotlinx.serialization.Serializable

/** Pantalla principal: listado de contabilidades. */
@Serializable
data object LedgersRoute

@Serializable
data object SettingsRoute

@Serializable
data class MonthRoute(val ledgerId: Long)

@Serializable
data class CategoriesRoute(val ledgerId: Long)

@Serializable
data class StatsRoute(val ledgerId: Long)

@Serializable
data class TransferRoute(val ledgerId: Long)

@Serializable
data class AssistantRoute(val ledgerId: Long)

/**
 * @param movementId movimiento a editar o `null` para crear uno nuevo.
 * @param date fecha ISO propuesta para el alta (normalmente dentro del mes visible).
 */
@Serializable
data class MovementEditorRoute(
    val ledgerId: Long,
    val movementId: Long? = null,
    val date: String? = null,
)
