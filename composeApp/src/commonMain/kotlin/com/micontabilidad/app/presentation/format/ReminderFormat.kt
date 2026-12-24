package com.micontabilidad.app.presentation.format

import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.domain.model.BudgetState
import com.micontabilidad.domain.model.Reminders

/**
 * Textos de las notificaciones del sistema (en pantalla se muestran con composables). No usan recursos de
 * Compose porque el aviso diario se genera sin interfaz y en el idioma elegido en la app.
 */
object ReminderFormat {

    fun title(language: AppLanguage) = language.pick("Mi contabilidad", "My accounting")

    fun channelName(language: AppLanguage) = language.pick("Avisos", "Reminders")

    fun channelDescription(language: AppLanguage) =
        language.pick("Pagos próximos y presupuestos en alerta", "Upcoming payments and budget alerts")

    /**
     * Una línea por pago próximo y por presupuesto en alerta; vacío si no hay nada que avisar.
     * [ledgerName] se antepone cuando hay que distinguir entre varias contabilidades.
     */
    fun lines(
        reminders: Reminders,
        language: AppLanguage = AppLanguage.SPANISH,
        ledgerName: String? = null,
    ): List<String> {
        val payments = reminders.upcomingPayments.map {
            val label = language.pick("Pago el", "Payment on")
            "$label ${DateFormat.date(it.date)}: ${it.title} (${MoneyFormat.display(it.amount)})"
        }
        val budgets = reminders.budgetAlerts.map {
            val status = if (it.state == BudgetState.EXCEEDED) {
                language.pick("superado", "exceeded")
            } else {
                language.pick("cerca del límite", "close to the limit")
            }
            val amounts = "${MoneyFormat.display(it.spent)} ${language.pick("de", "of")} ${MoneyFormat.display(it.limit)}"
            language.pick(
                "Presupuesto de ${it.category.name} $status: $amounts",
                "${it.category.name} budget $status: $amounts",
            )
        }
        val prefix = ledgerName?.let { "$it: " }.orEmpty()
        return (payments + budgets).map { prefix + it }
    }

    private fun AppLanguage.pick(spanish: String, english: String) =
        if (this == AppLanguage.ENGLISH) english else spanish
}
