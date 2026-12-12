package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * Deja de repetir un movimiento recurrente a partir de [from] (incluida): las apariciones anteriores
 * se conservan y desde esa fecha no vuelve a contar. Para reanudarlo basta con quitar su fecha de fin.
 */
class StopRecurrenceUseCase(private val repository: MovementRepository) {
    suspend operator fun invoke(movementId: Long, from: LocalDate): Result<Unit> = runCatching {
        val movement = repository.getMovement(movementId)
            ?: throw MovementValidationException(MovementError.NOT_FOUND)
        if (!movement.isRecurring) throw MovementValidationException(MovementError.NOT_RECURRING)
        val lastDay = from.minus(1, DateTimeUnit.DAY)
        if (lastDay < movement.startDate) throw MovementValidationException(MovementError.END_BEFORE_START)
        repository.save(movement.withUntil(lastDay))
    }.map { }
}
