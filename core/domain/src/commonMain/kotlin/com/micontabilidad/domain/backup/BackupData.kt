package com.micontabilidad.domain.backup

import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Movement

/** Clave del saldo de partida de la previsión dentro de [BackupData.settings]. */
const val STARTING_BALANCE_KEY = "forecast_starting_balance_cents"

/** Los datos de una contabilidad, tal y como se guardan y restauran en una copia de seguridad. */
data class BackupData(
    val categories: List<Category>,
    val movements: List<Movement>,
    val budgets: List<Budget>,
    val settings: Map<String, String>,
)

/** El archivo no es una copia válida o es de una versión más nueva de la app. */
class BackupFormatException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)
