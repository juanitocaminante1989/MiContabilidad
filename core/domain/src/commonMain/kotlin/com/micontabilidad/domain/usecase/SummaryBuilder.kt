package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.BudgetProgress
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementOccurrence
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.sum
import kotlinx.datetime.YearMonth

/** Construye el resumen de [month] a partir de los movimientos, categorías y presupuestos. */
internal fun buildMonthSummary(
    month: YearMonth,
    movements: List<Movement>,
    categories: List<Category>,
    budgets: List<Budget> = emptyList(),
): MonthSummary {
    val categoriesById = categories.associateBy { it.id }
    val occurrences = movements.flatMap { movement ->
        movement.occurrenceDatesIn(month).map { date ->
            MovementOccurrence(
                movementId = movement.id,
                title = movement.title,
                type = movement.type,
                nature = movement.nature,
                category = categoriesById[movement.categoryId],
                date = date,
                amount = movement.amountAt(date),
                isRecurring = movement.isRecurring,
            )
        }
    }.sortedWith(compareBy({ it.date }, { it.title }))
    return MonthSummary(month, occurrences, budgetProgress(occurrences, categoriesById, budgets))
}

private fun budgetProgress(
    occurrences: List<MovementOccurrence>,
    categoriesById: Map<Long, Category>,
    budgets: List<Budget>,
): List<BudgetProgress> {
    val spentByCategory: Map<Long?, Money> = occurrences
        .filter { it.type == MovementType.EXPENSE }
        .groupBy { it.category?.id }
        .mapValues { (_, items) -> items.map { it.amount }.sum() }
    return budgets.mapNotNull { budget ->
        val category = categoriesById[budget.categoryId] ?: return@mapNotNull null
        BudgetProgress(category, budget.limit, spentByCategory[category.id] ?: Money.ZERO)
    }.sortedByDescending { it.percent }
}
