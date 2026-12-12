package com.micontabilidad.app.presentation.format

import com.micontabilidad.domain.model.BudgetState
import com.micontabilidad.domain.model.Reminders

/** Texto de los avisos para las notificaciones del sistema (en pantalla se muestran con composables). */
object ReminderFormat {

    const val TITLE = "Mi contabilidad"

    /** Una línea por pago próximo y por presupuesto en alerta; vacío si no hay nada que avisar. */
    fun lines(reminders: Reminders): List<String> {
        val payments = reminders.upcomingPayments.map {
            "Pago el ${DateFormat.date(it.date)}: ${it.title} (${MoneyFormat.display(it.amount)})"
        }
        val budgets = reminders.budgetAlerts.map {
            val status = if (it.state == BudgetState.EXCEEDED) "superado" else "cerca del límite"
            "Presupuesto de ${it.category.name} $status: ${MoneyFormat.display(it.spent)} de ${MoneyFormat.display(it.limit)}"
        }
        return payments + budgets
    }
}
