package com.micontabilidad.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number
import kotlinx.datetime.yearMonth
import kotlin.math.min

/**
 * Ingreso o gasto. Es el agregado principal del dominio: contiene su regla de repetición
 * y el historial de importes, de modo que el importe de cada ocurrencia depende de su fecha.
 *
 * @param startDate fecha del movimiento si es puntual, o de la primera ocurrencia si es recurrente.
 * @param amountHistory cambios de importe ordenados por fecha; el primero empieza en [startDate].
 */
data class Movement(
    val id: Long = NO_ID,
    val title: String,
    val type: MovementType,
    val nature: MovementNature,
    val categoryId: Long,
    val startDate: LocalDate,
    val recurrence: Recurrence,
    val amountHistory: List<AmountChange>,
) {
    init {
        require(amountHistory.isNotEmpty()) { "Un movimiento necesita al menos un importe" }
        require(amountHistory.zipWithNext().all { (a, b) -> a.effectiveFrom < b.effectiveFrom }) {
            "El historial de importes debe estar ordenado y sin fechas repetidas"
        }
    }

    val isRecurring: Boolean get() = recurrence is Recurrence.Monthly

    /** Importe vigente en [date], o el primero si la fecha es anterior al inicio. */
    fun amountAt(date: LocalDate): Money =
        (amountHistory.lastOrNull { it.effectiveFrom <= date } ?: amountHistory.first()).amount

    /** Fecha en la que el movimiento ocurre dentro de [month], o `null` si no ocurre. */
    fun occurrenceDateIn(month: YearMonth): LocalDate? = when (val rule = recurrence) {
        Recurrence.None -> startDate.takeIf { it.yearMonth == month }
        is Recurrence.Monthly -> {
            val startMonth = startDate.yearMonth
            if (month < startMonth) {
                null
            } else {
                val day = min(startDate.day, month.numberOfDays)
                val date = LocalDate(month.year, month.month.number, day)
                date.takeIf { rule.until == null || it <= rule.until }
            }
        }
    }

    /** Sustituye todo el historial por un único importe (corrección del valor). */
    fun withAmount(amount: Money): Movement =
        copy(amountHistory = listOf(AmountChange(startDate, amount)))

    /**
     * Aplica un nuevo importe a partir de [from] (incluida). Los importes anteriores se conservan,
     * así como los cambios programados posteriores a [from].
     */
    fun withAmountFrom(from: LocalDate, amount: Money): Movement {
        if (from <= startDate) {
            val later = amountHistory.filter { it.effectiveFrom > startDate }
            return copy(amountHistory = listOf(AmountChange(startDate, amount)) + later)
        }
        val updated = amountHistory.filterNot { it.effectiveFrom == from } + AmountChange(from, amount)
        return copy(amountHistory = updated.sortedBy { it.effectiveFrom })
    }

    /** Cambia la fecha de inicio manteniendo coherente el primer tramo del historial. */
    fun withStartDate(date: LocalDate): Movement {
        val later = amountHistory.drop(1).filter { it.effectiveFrom > date }
        val first = AmountChange(date, amountHistory.first().amount)
        return copy(startDate = date, amountHistory = listOf(first) + later)
    }

    companion object {
        const val NO_ID = 0L
    }
}
