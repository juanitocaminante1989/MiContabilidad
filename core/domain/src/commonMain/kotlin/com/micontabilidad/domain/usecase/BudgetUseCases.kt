package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow

class ObserveBudgetsUseCase(private val repository: BudgetRepository) {
    operator fun invoke(): Flow<List<Budget>> = repository.observeBudgets()
}

class SetBudgetUseCase(private val repository: BudgetRepository) {
    suspend operator fun invoke(categoryId: Long, limit: Money): Result<Unit> = runCatching {
        if (!limit.isPositive) throw MovementValidationException(MovementError.NON_POSITIVE_AMOUNT)
        repository.set(categoryId, limit)
    }
}

class RemoveBudgetUseCase(private val repository: BudgetRepository) {
    suspend operator fun invoke(categoryId: Long) = repository.remove(categoryId)
}
