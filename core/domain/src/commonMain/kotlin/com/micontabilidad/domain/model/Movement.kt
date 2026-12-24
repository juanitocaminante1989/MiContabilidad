package com.micontabilidad.domain.model

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import kotlinx.datetime.number
import kotlinx.datetime.plus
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
    /** Contabilidad a la que pertenece. */
    val ledgerId: Long,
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

    val isRecurring: Boolean get() = recurrence is Recurrence.Repeating

    /** Importe vigente en [date], o el primero si la fecha es anterior al inicio. */
    fun amountAt(date: LocalDate): Money =
        (amountHistory.lastOrNull { it.effectiveFrom <= date } ?: amountHistory.first()).amount

    /** Fechas en las que el movimiento ocurre dentro de [month] (varias si es semanal). */
    fun occurrenceDatesIn(month: YearMonth): List<LocalDate> = when (val rule = recurrence) {
        Recurrence.None -> listOfNotNull(startDate.takeIf { it.yearMonth == month })
        is Recurrence.Monthly -> monthlyDates(month, step = 1, until = rule.until)
        is Recurrence.EveryMonths -> monthlyDates(month, step = rule.months, until = rule.until)
        is Recurrence.Weekly -> weeklyDates(month, rule)
    }

    /** Primera fecha en la que el movimiento ocurre dentro de [month], o `null` si no ocurre. */
    fun occurrenceDateIn(month: YearMonth): LocalDate? = occurrenceDatesIn(month).firstOrNull()

    private fun monthlyDates(month: YearMonth, step: Int, until: LocalDate?): List<LocalDate> {
        val startMonth = startDate.yearMonth
        val elapsed = (month.year - startMonth.year) * MONTHS_PER_YEAR + (month.month.number - startMonth.month.number)
        if (elapsed < 0 || elapsed % step != 0) return emptyList()
        val date = LocalDate(month.year, month.month.number, min(startDate.day, month.numberOfDays))
        return if (until == null || date <= until) listOf(date) else emptyList()
    }

    private fun weeklyDates(month: YearMonth, rule: Recurrence.Weekly): List<LocalDate> {
        val stepDays = rule.weeks * DAYS_PER_WEEK
        val last = month.lastDay
        if (startDate > last) return emptyList()
        var date = if (startDate >= month.firstDay) {
            startDate
        } else {
            val steps = (startDate.daysUntil(month.firstDay) + stepDays - 1) / stepDays
            startDate.plus(steps * stepDays, DateTimeUnit.DAY)
        }
        val dates = mutableListOf<LocalDate>()
        while (date <= last && (rule.until == null || date <= rule.until)) {
            dates += date
            date = date.plus(stepDays, DateTimeUnit.DAY)
        }
        return dates
    }

    /** Cambia la fecha de fin de un movimiento recurrente; en uno puntual no hace nada. */
    fun withUntil(until: LocalDate?): Movement =
        (recurrence as? Recurrence.Repeating)?.let { copy(recurrence = it.withUntil(until)) } ?: this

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
        private const val MONTHS_PER_YEAR = 12
        private const val DAYS_PER_WEEK = 7
    }
}
