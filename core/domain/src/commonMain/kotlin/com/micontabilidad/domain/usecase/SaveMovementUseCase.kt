package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/** Datos editables de un movimiento tal y como los introduce el usuario. */
data class MovementInput(
    val id: Long? = null,
    val ledgerId: Long,
    val title: String,
    val type: MovementType,
    val nature: MovementNature,
    val categoryId: Long,
    val date: LocalDate,
    val recurrence: Recurrence,
    val amount: Money,
)

/**
 * Crea un movimiento o actualiza uno existente. Al editar, [MovementInput.amount] corrige el importe
 * inicial (y se mantienen los cambios posteriores); para un cambio a partir de una fecha usa
 * [ChangeAmountFromDateUseCase]. La categoría debe existir: los movimientos pueden llegar de fuentes
 * distintas al formulario (por ejemplo, el asistente).
 */
class SaveMovementUseCase(
    private val repository: MovementRepository,
    private val categoryRepository: CategoryRepository,
) {
    suspend operator fun invoke(input: MovementInput): Result<Long> = runCatching {
        validate(input)
        if (categoryRepository.observeCategories().first().none { it.id == input.categoryId }) {
            throw MovementValidationException(MovementError.CATEGORY_NOT_FOUND)
        }
        val movement = input.id?.let { id ->
            val current = repository.getMovement(id)?.takeIf { it.ledgerId == input.ledgerId }
                ?: throw MovementValidationException(MovementError.NOT_FOUND)
            current.applyEdition(input)
        } ?: input.toNewMovement()
        repository.save(movement)
    }

    private fun validate(input: MovementInput) {
        if (input.title.isBlank()) throw MovementValidationException(MovementError.EMPTY_TITLE)
        if (!input.amount.isPositive) throw MovementValidationException(MovementError.NON_POSITIVE_AMOUNT)
        val until = (input.recurrence as? Recurrence.Repeating)?.until
        if (until != null && until < input.date) {
            throw MovementValidationException(MovementError.END_BEFORE_START)
        }
    }

    private fun Movement.applyEdition(input: MovementInput): Movement {
        val edited = copy(
            title = input.title.trim(),
            type = input.type,
            nature = input.nature,
            categoryId = input.categoryId,
            recurrence = input.recurrence,
        ).withStartDate(input.date)
        // El importe del formulario es el inicial: se corrige ese tramo y se conservan
        // los cambios programados a partir de fechas posteriores.
        return if (edited.isRecurring) {
            edited.withAmountFrom(edited.startDate, input.amount)
        } else {
            edited.withAmount(input.amount)
        }
    }

    private fun MovementInput.toNewMovement() = Movement(
        ledgerId = ledgerId,
        title = title.trim(),
        type = type,
        nature = nature,
        categoryId = categoryId,
        startDate = date,
        recurrence = recurrence,
        amountHistory = listOf(AmountChange(date, amount)),
    )
}
