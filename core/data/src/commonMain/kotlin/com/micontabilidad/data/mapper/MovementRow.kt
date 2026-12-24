package com.micontabilidad.data.mapper

import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import kotlinx.datetime.LocalDate

/** Fila plana de la consulta movimiento + cambio de importe. */
internal data class MovementRow(
    val id: Long,
    val title: String,
    val type: String,
    val nature: String,
    val categoryId: Long,
    val startDate: String,
    val isRecurring: Long,
    val endDate: String?,
    val recurrenceUnit: String,
    val recurrenceInterval: Long,
    val ledgerId: Long,
    val effectiveFrom: String,
    val amountCents: Long,
)

/** Constructor compatible con los mappers generados por SQLDelight. */
@Suppress("LongParameterList")
internal fun movementRow(
    id: Long,
    title: String,
    type: String,
    nature: String,
    categoryId: Long,
    startDate: String,
    isRecurring: Long,
    endDate: String?,
    recurrenceUnit: String,
    recurrenceInterval: Long,
    ledgerId: Long,
    effectiveFrom: String,
    amountCents: Long,
) = MovementRow(
    id, title, type, nature, categoryId, startDate, isRecurring, endDate,
    recurrenceUnit, recurrenceInterval, ledgerId, effectiveFrom, amountCents,
)

/** Agrupa las filas por movimiento y reconstruye cada agregado con su historial. */
internal fun List<MovementRow>.toMovements(): List<Movement> =
    groupBy { it.id }.values.map { rows ->
        val head = rows.first()
        Movement(
            id = head.id,
            ledgerId = head.ledgerId,
            title = head.title,
            type = MovementType.valueOf(head.type),
            nature = MovementNature.valueOf(head.nature),
            categoryId = head.categoryId,
            startDate = LocalDate.parse(head.startDate),
            recurrence = head.toRecurrence(),
            amountHistory = rows.map { AmountChange(LocalDate.parse(it.effectiveFrom), Money(it.amountCents)) },
        )
    }

private const val UNIT_MONTH = "MONTH"
private const val UNIT_WEEK = "WEEK"

private fun MovementRow.toRecurrence(): Recurrence {
    if (isRecurring != 1L) return Recurrence.None
    val until = endDate?.let(LocalDate::parse)
    return if (recurrenceUnit == UNIT_WEEK) {
        Recurrence.Weekly(recurrenceInterval.toInt(), until)
    } else {
        Recurrence.everyMonths(recurrenceInterval.toInt(), until)
    }
}

internal val Movement.isRecurringFlag: Long get() = if (isRecurring) 1L else 0L

internal val Movement.endDateOrNull: String?
    get() = (recurrence as? Recurrence.Repeating)?.until?.toString()

internal val Movement.recurrenceUnit: String
    get() = if (recurrence is Recurrence.Weekly) UNIT_WEEK else UNIT_MONTH

internal val Movement.recurrenceInterval: Long
    get() = when (val rule = recurrence) {
        is Recurrence.Weekly -> rule.weeks.toLong()
        is Recurrence.EveryMonths -> rule.months.toLong()
        else -> 1L
    }
