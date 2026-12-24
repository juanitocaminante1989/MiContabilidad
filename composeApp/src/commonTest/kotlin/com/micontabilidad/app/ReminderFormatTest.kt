package com.micontabilidad.app

import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.app.presentation.format.ReminderFormat
import com.micontabilidad.domain.model.BudgetProgress
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Reminders
import com.micontabilidad.domain.model.UpcomingPayment
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReminderFormatTest {

    @Test
    fun describesPaymentsAndBudgetAlerts() {
        val reminders = Reminders(
            upcomingPayments = listOf(UpcomingPayment(1, "Luz", LocalDate(2027, 3, 17), Money(3050))),
            budgetAlerts = listOf(
                BudgetProgress(Category(1, "Ocio"), limit = Money(2000), spent = Money(3200)),
                BudgetProgress(Category(2, "Casa"), limit = Money(10000), spent = Money(8500)),
            ),
        )
        assertEquals(
            listOf(
                "Pago el 17/03/2027: Luz (30,50 €)",
                "Presupuesto de Ocio superado: 32,00 € de 20,00 €",
                "Presupuesto de Casa cerca del límite: 85,00 € de 100,00 €",
            ),
            ReminderFormat.lines(reminders),
        )
    }

    @Test
    fun noRemindersMeansNoLines() {
        assertTrue(ReminderFormat.lines(Reminders(emptyList(), emptyList())).isEmpty())
    }

    @Test
    fun linesUseTheChosenLanguageAndTheLedgerName() {
        val reminders = Reminders(
            upcomingPayments = emptyList(),
            budgetAlerts = listOf(BudgetProgress(Category(1, "Ocio"), limit = Money(2000), spent = Money(3200))),
        )
        assertEquals(
            listOf("Casa: Ocio budget exceeded: 32,00 € of 20,00 €"),
            ReminderFormat.lines(reminders, AppLanguage.ENGLISH, ledgerName = "Casa"),
        )
    }
}
