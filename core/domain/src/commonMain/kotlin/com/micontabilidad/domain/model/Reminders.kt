package com.micontabilidad.domain.model

import kotlinx.datetime.LocalDate

/** Gasto que vence en los próximos días. */
data class UpcomingPayment(
    val movementId: Long,
    val title: String,
    val date: LocalDate,
    val amount: Money,
)

/** Avisos pendientes: pagos próximos y presupuestos cerca del límite o superados este mes. */
data class Reminders(
    val upcomingPayments: List<UpcomingPayment>,
    val budgetAlerts: List<BudgetProgress>,
) {
    val isEmpty: Boolean get() = upcomingPayments.isEmpty() && budgetAlerts.isEmpty()
}
