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
    effectiveFrom: String,
    amountCents: Long,
) = MovementRow(id, title, type, nature, categoryId, startDate, isRecurring, endDate, effectiveFrom, amountCents)

/** Agrupa las filas por movimiento y reconstruye cada agregado con su historial. */
internal fun List<MovementRow>.toMovements(): List<Movement> =
    groupBy { it.id }.values.map { rows ->
        val head = rows.first()
        Movement(
            id = head.id,
            title = head.title,
            type = MovementType.valueOf(head.type),
            nature = MovementNature.valueOf(head.nature),
            categoryId = head.categoryId,
            startDate = LocalDate.parse(head.startDate),
            recurrence = if (head.isRecurring == 1L) {
                Recurrence.Monthly(until = head.endDate?.let(LocalDate::parse))
            } else {
                Recurrence.None
            },
            amountHistory = rows.map { AmountChange(LocalDate.parse(it.effectiveFrom), Money(it.amountCents)) },
        )
    }

internal val Movement.isRecurringFlag: Long get() = if (isRecurring) 1L else 0L

internal val Movement.endDateOrNull: String?
    get() = (recurrence as? Recurrence.Monthly)?.until?.toString()
