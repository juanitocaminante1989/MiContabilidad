package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow

class ObserveBudgetsUseCase(private val repository: BudgetRepository) {
    operator fun invoke(ledgerId: Long): Flow<List<Budget>> = repository.observeBudgets(ledgerId)
}

class SetBudgetUseCase(private val repository: BudgetRepository) {
    suspend operator fun invoke(ledgerId: Long, categoryId: Long, limit: Money): Result<Unit> = runCatching {
        if (!limit.isPositive) throw MovementValidationException(MovementError.NON_POSITIVE_AMOUNT)
        repository.set(ledgerId, categoryId, limit)
    }
}

class RemoveBudgetUseCase(private val repository: BudgetRepository) {
    suspend operator fun invoke(ledgerId: Long, categoryId: Long) = repository.remove(ledgerId, categoryId)
}
