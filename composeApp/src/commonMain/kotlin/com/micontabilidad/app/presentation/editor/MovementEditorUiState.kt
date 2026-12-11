package com.micontabilidad.app.presentation.editor

import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import kotlinx.datetime.LocalDate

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
    val isRecurring: Boolean = false,
    val endDate: LocalDate? = null,
    val amountHistory: List<AmountChange> = emptyList(),
    val amountChange: AmountChangeForm,
    val error: EditorError? = null,
    val isSaving: Boolean = false,
    val isFinished: Boolean = false,
) {
    val isNew: Boolean get() = movementId == null
    val selectedCategory: Category? get() = categories.firstOrNull { it.id == categoryId }

    /** El cambio de importe desde una fecha solo tiene sentido en movimientos recurrentes guardados. */
    val canChangeAmountFromDate: Boolean get() = !isNew && isRecurring
}

/** Formulario para aplicar un nuevo importe a partir de una fecha. */
data class AmountChangeForm(
    val from: LocalDate,
    val amountText: String = "",
)

sealed interface EditorError {
    data class Validation(val error: MovementError) : EditorError
    data object InvalidAmount : EditorError
    data object MissingCategory : EditorError
    data object Unexpected : EditorError
}
