package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.datetime.LocalDate

/**
 * Cambia el importe de un movimiento a partir de una fecha: los meses anteriores conservan
 * el importe que tenían y los posteriores contabilizan el nuevo valor.
 */
class ChangeAmountFromDateUseCase(
    private val repository: MovementRepository,
) {
    suspend operator fun invoke(movementId: Long, from: LocalDate, amount: Money): Result<Unit> = runCatching {
        if (!amount.isPositive) throw MovementValidationException(MovementError.NON_POSITIVE_AMOUNT)
        val movement = repository.getMovement(movementId)
            ?: throw MovementValidationException(MovementError.NOT_FOUND)
        repository.save(movement.withAmountFrom(from, amount))
    }
}
