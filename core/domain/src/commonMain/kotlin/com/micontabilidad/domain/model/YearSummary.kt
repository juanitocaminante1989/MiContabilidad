package com.micontabilidad.domain.model

/** Variación de un mes respecto al anterior (positivo = ha subido). */
data class MonthComparison(
    val incomeChange: Money,
    val expenseChange: Money,
    val balanceChange: Money,
)

/**
 * Resumen de un año natural.
 * @param months los doce meses, de enero a diciembre.
 * @param previousDecember diciembre del año anterior, para comparar enero.
 */
data class YearSummary(
    val year: Int,
    val months: List<MonthSummary>,
    val previousDecember: MonthSummary? = null,
) {
    val totalIncome: Money = months.map { it.totalIncome }.sum()
    val totalExpense: Money = months.map { it.totalExpense }.sum()
    val balance: Money = totalIncome - totalExpense

    /** Gasto total por categoría durante el año, de mayor a menor. */
    val expensesByCategory: List<CategoryTotal> = months.flatMap { it.expensesByCategory }
        .groupBy { it.category }
        .map { (category, totals) -> CategoryTotal(category, totals.map { it.total }.sum()) }
        .sortedByDescending { it.total }

    /** Media mensual de gasto por categoría (total anual entre doce meses). */
    val averageExpenseByCategory: List<CategoryTotal> =
        expensesByCategory.map { CategoryTotal(it.category, Money(it.total.cents / months.size.coerceAtLeast(1))) }

    /** Comparación del mes de índice [index] (0 = enero) con el anterior. */
    fun comparison(index: Int): MonthComparison? {
        val previous = if (index == 0) previousDecember else months.getOrNull(index - 1)
        val current = months.getOrNull(index) ?: return null
        previous ?: return null
        return MonthComparison(
            incomeChange = current.totalIncome - previous.totalIncome,
            expenseChange = current.totalExpense - previous.totalExpense,
            balanceChange = current.balance - previous.balance,
        )
    }
}
