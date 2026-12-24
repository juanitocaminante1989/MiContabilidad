package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.repository.BudgetRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.YearMonth

/** Calcula, de forma reactiva, el desglose de un mes a partir de los movimientos guardados. */
class ObserveMonthSummaryUseCase(
    private val movementRepository: MovementRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
) {
    operator fun invoke(ledgerId: Long, month: YearMonth): Flow<MonthSummary> =
        combine(
            movementRepository.observeMovementsIn(ledgerId, month),
            categoryRepository.observeCategories(),
            budgetRepository.observeBudgets(ledgerId),
        ) { movements, categories, budgets -> buildSummary(month, movements, categories, budgets) }

    internal fun buildSummary(
        month: YearMonth,
        movements: List<Movement>,
        categories: List<Category>,
        budgets: List<Budget> = emptyList(),
    ): MonthSummary = buildMonthSummary(month, movements, categories, budgets)
}
