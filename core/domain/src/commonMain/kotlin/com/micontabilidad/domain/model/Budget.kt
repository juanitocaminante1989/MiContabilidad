package com.micontabilidad.domain.model

/** Límite mensual de gasto de una categoría. Se aplica igual a todos los meses. */
data class Budget(
    val categoryId: Long,
    val limit: Money,
)

enum class BudgetState { OK, NEAR, EXCEEDED }

/** Gasto de una categoría en un mes frente a su presupuesto. */
data class BudgetProgress(
    val category: Category,
    val limit: Money,
    val spent: Money,
) {
    init {
        require(limit.isPositive) { "El presupuesto debe ser positivo" }
    }

    val remaining: Money get() = limit - spent

    /** Porcentaje consumido (puede superar 100). */
    val percent: Int get() = (spent.cents * 100 / limit.cents).toInt()

    val state: BudgetState
        get() = when {
            spent > limit -> BudgetState.EXCEEDED
            percent >= NEAR_THRESHOLD_PERCENT -> BudgetState.NEAR
            else -> BudgetState.OK
        }

    companion object {
        /** A partir de este porcentaje consumido se avisa de que el presupuesto está cerca del límite. */
        const val NEAR_THRESHOLD_PERCENT = 80
    }
}
