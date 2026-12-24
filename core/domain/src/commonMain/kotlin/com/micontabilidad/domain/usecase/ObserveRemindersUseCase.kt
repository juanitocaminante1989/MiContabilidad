package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Reminders
import com.micontabilidad.domain.model.UpcomingPayment
import com.micontabilidad.domain.repository.BudgetRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.time.DateProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

/**
 * Pagos que vencen entre hoy y [daysAhead] días y presupuestos del mes actual que requieren atención.
 * Lo usan la pantalla principal y, en Android, el aviso diario del sistema.
 */
class ObserveRemindersUseCase(
    private val movementRepository: MovementRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val dateProvider: DateProvider,
) {
    operator fun invoke(ledgerId: Long, daysAhead: Int = DEFAULT_DAYS_AHEAD): Flow<Reminders> {
        val today = dateProvider.today()
        val limit = today.plus(daysAhead, DateTimeUnit.DAY)
        return combine(
            movementRepository.observeMovementsBetween(ledgerId, today.yearMonth, limit.yearMonth),
            categoryRepository.observeCategories(),
            budgetRepository.observeBudgets(ledgerId),
        ) { movements, categories, budgets ->
            val payments = listOf(today.yearMonth, limit.yearMonth).distinct().flatMap { month ->
                buildMonthSummary(month, movements, categories).occurrences
            }.filter { it.type == MovementType.EXPENSE && it.date >= today && it.date <= limit }
                .map { UpcomingPayment(it.movementId, it.title, it.date, it.amount) }
                .sortedBy { it.date }
            val alerts = buildMonthSummary(today.yearMonth, movements, categories, budgets).budgetAlerts
            Reminders(payments, alerts)
        }
    }

    companion object {
        const val DEFAULT_DAYS_AHEAD = 3
    }
}
