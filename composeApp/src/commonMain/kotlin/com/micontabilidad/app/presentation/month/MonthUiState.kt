package com.micontabilidad.app.presentation.month

import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.MovementFilter
import com.micontabilidad.domain.model.Reminders
import kotlinx.datetime.YearMonth

data class MonthUiState(
    val month: YearMonth,
    val isCurrentMonth: Boolean,
    /** Resumen ya filtrado por [filter]; sus presupuestos no se filtran. */
    val summary: MonthSummary? = null,
    val filter: MovementFilter = MovementFilter(),
    val categories: List<Category> = emptyList(),
    val reminders: Reminders? = null,
    val ledgerName: String = "",
    /** La contabilidad ya no existe: hay que volver al listado. */
    val isLedgerMissing: Boolean = false,
) {
    val isLoading: Boolean get() = summary == null
}
