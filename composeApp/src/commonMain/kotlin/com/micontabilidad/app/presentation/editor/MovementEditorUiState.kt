package com.micontabilidad.app.presentation.editor

import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import kotlinx.datetime.LocalDate

/** Cada cuánto se repite un movimiento, tal y como se elige en el formulario. */
enum class RecurrenceFrequency { NONE, WEEKLY, EVERY_N_WEEKS, MONTHLY, QUARTERLY, SEMIANNUAL, YEARLY, EVERY_N_MONTHS }

data class MovementEditorUiState(
    val movementId: Long? = null,
    val isLoading: Boolean = false,
    val title: String = "",
    val amountText: String = "",
    val type: MovementType = MovementType.EXPENSE,
    val nature: MovementNature = MovementNature.FIXED,
    val categories: List<Category> = emptyList(),
    val categoryId: Long? = null,
    val date: LocalDate,
    val frequency: RecurrenceFrequency = RecurrenceFrequency.NONE,
    /** Intervalo escrito por el usuario para [RecurrenceFrequency.EVERY_N_WEEKS] y [RecurrenceFrequency.EVERY_N_MONTHS]. */
    val intervalText: String = "2",
    val endDate: LocalDate? = null,
    val amountHistory: List<AmountChange> = emptyList(),
    val amountChange: AmountChangeForm,
    val stopFrom: LocalDate,
    val error: EditorError? = null,
    val isSaving: Boolean = false,
    val isFinished: Boolean = false,
) {
    val isNew: Boolean get() = movementId == null
    val selectedCategory: Category? get() = categories.firstOrNull { it.id == categoryId }
    val isRecurring: Boolean get() = frequency != RecurrenceFrequency.NONE
    val needsInterval: Boolean
        get() = frequency == RecurrenceFrequency.EVERY_N_WEEKS || frequency == RecurrenceFrequency.EVERY_N_MONTHS

    /** El cambio de importe desde una fecha solo tiene sentido en movimientos recurrentes guardados. */
    val canChangeAmountFromDate: Boolean get() = !isNew && isRecurring

    /** Dejar de repetir desde una fecha: movimientos recurrentes ya guardados. */
    val canStopRecurrence: Boolean get() = !isNew && isRecurring
}

/** Formulario para aplicar un nuevo importe a partir de una fecha. */
data class AmountChangeForm(
    val from: LocalDate,
    val amountText: String = "",
)

sealed interface EditorError {
    data class Validation(val error: MovementError) : EditorError
    data object InvalidAmount : EditorError
    data object InvalidInterval : EditorError
    data object MissingCategory : EditorError
    data object Unexpected : EditorError
}

internal const val MAX_WEEKS_INTERVAL = 52
internal const val MAX_MONTHS_INTERVAL = 120

/** Convierte la frecuencia elegida en una regla de dominio; `null` si el intervalo escrito no es válido. */
internal fun MovementEditorUiState.toRecurrence(): Recurrence? {
    val until = endDate
    val interval = intervalText.trim().toIntOrNull()
    return when (frequency) {
        RecurrenceFrequency.NONE -> Recurrence.None
        RecurrenceFrequency.WEEKLY -> Recurrence.Weekly(1, until)
        RecurrenceFrequency.MONTHLY -> Recurrence.Monthly(until)
        RecurrenceFrequency.QUARTERLY -> Recurrence.everyMonths(3, until)
        RecurrenceFrequency.SEMIANNUAL -> Recurrence.everyMonths(6, until)
        RecurrenceFrequency.YEARLY -> Recurrence.everyMonths(12, until)
        RecurrenceFrequency.EVERY_N_WEEKS ->
            interval?.takeIf { it in 1..MAX_WEEKS_INTERVAL }?.let { Recurrence.Weekly(it, until) }
        RecurrenceFrequency.EVERY_N_MONTHS ->
            interval?.takeIf { it in 1..MAX_MONTHS_INTERVAL }?.let { Recurrence.everyMonths(it, until) }
    }
}

/** Frecuencia e intervalo que representan una regla de dominio en el formulario. */
internal fun Recurrence.toFrequency(): Pair<RecurrenceFrequency, Int?> = when (this) {
    Recurrence.None -> RecurrenceFrequency.NONE to null
    is Recurrence.Weekly ->
        if (weeks == 1) RecurrenceFrequency.WEEKLY to null else RecurrenceFrequency.EVERY_N_WEEKS to weeks
    is Recurrence.Monthly -> RecurrenceFrequency.MONTHLY to null
    is Recurrence.EveryMonths -> when (months) {
        3 -> RecurrenceFrequency.QUARTERLY to null
        6 -> RecurrenceFrequency.SEMIANNUAL to null
        12 -> RecurrenceFrequency.YEARLY to null
        else -> RecurrenceFrequency.EVERY_N_MONTHS to months
    }
}
