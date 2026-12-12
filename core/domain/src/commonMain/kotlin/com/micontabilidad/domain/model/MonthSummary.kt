package com.micontabilidad.domain.model

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

/** Aparición concreta de un movimiento en un mes, con el importe vigente en su fecha. */
data class MovementOccurrence(
    val movementId: Long,
    val title: String,
    val type: MovementType,
    val nature: MovementNature,
    val category: Category?,
    val date: LocalDate,
    val amount: Money,
    val isRecurring: Boolean,
)

/** Total acumulado por categoría, usado en las gráficas de desglose. */
data class CategoryTotal(
    val category: Category?,
    val total: Money,
)

/** Desglose de un mes: ocurrencias, totales y agrupación por categoría. */
data class MonthSummary(
    val month: YearMonth,
    val occurrences: List<MovementOccurrence>,
    val budgets: List<BudgetProgress> = emptyList(),
) {
    val totalIncome: Money = occurrences.totalOf(MovementType.INCOME)
    val totalExpense: Money = occurrences.totalOf(MovementType.EXPENSE)
    val balance: Money = totalIncome - totalExpense

    val expensesByCategory: List<CategoryTotal> = occurrences.byCategory(MovementType.EXPENSE)
    val incomesByCategory: List<CategoryTotal> = occurrences.byCategory(MovementType.INCOME)

    /** Presupuestos que están cerca del límite o ya se han superado. */
    val budgetAlerts: List<BudgetProgress> get() = budgets.filter { it.state != BudgetState.OK }

    /** Resumen con solo las ocurrencias que cumplen [filter]; los presupuestos no se ven afectados. */
    fun filtered(filter: MovementFilter): MonthSummary =
        if (filter.isActive) MonthSummary(month, occurrences.filter(filter::matches), budgets) else this

    private companion object {
        fun List<MovementOccurrence>.totalOf(type: MovementType): Money =
            filter { it.type == type }.map { it.amount }.sum()

        fun List<MovementOccurrence>.byCategory(type: MovementType): List<CategoryTotal> =
            filter { it.type == type }
                .groupBy { it.category }
                .map { (category, items) -> CategoryTotal(category, items.map { it.amount }.sum()) }
                .sortedByDescending { it.total }
    }
}
