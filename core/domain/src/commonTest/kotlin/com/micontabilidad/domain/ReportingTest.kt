package com.micontabilidad.domain

import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementFilter
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementOccurrence
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ObserveForecastUseCase
import com.micontabilidad.domain.usecase.ObserveRemindersUseCase
import com.micontabilidad.domain.usecase.ObserveStartingBalanceUseCase
import com.micontabilidad.domain.usecase.ObserveYearSummaryUseCase
import com.micontabilidad.domain.usecase.SetStartingBalanceUseCase
import com.micontabilidad.domain.usecase.StopRecurrenceUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReportingTest {

    private val categories = InMemoryCategoryRepository()
    private val budgets = InMemoryBudgetRepository()
    private val movements = InMemoryMovementRepository()
    private val settings = InMemorySettingsRepository()
    private val today = LocalDate(2027, 3, 15)
    private val dateProvider = DateProvider { today }

    private fun occurrence(title: String, type: MovementType, nature: MovementNature, categoryId: Long?, day: Int) =
        MovementOccurrence(
            movementId = day.toLong(),
            title = title,
            type = type,
            nature = nature,
            category = categoryId?.let { categories.items.value.first { c -> c.id == it } },
            date = LocalDate(2027, 3, day),
            amount = euros(10),
            isRecurring = false,
        )

    // ---------- Filtros ----------

    @Test
    fun filterSearchesTitleAndCategoryIgnoringCaseAndAccents() {
        val nomina = occurrence("Nómina marzo", MovementType.INCOME, MovementNature.FIXED, 2, 1)
        val compra = occurrence("Compra", MovementType.EXPENSE, MovementNature.VARIABLE, 3, 2)
        val sinCategoria = occurrence("Regalo", MovementType.EXPENSE, MovementNature.VARIABLE, null, 3)
        val summary = MonthSummary(YearMonth(2027, 3), listOf(nomina, compra, sinCategoria))

        assertEquals(listOf(nomina), summary.filtered(MovementFilter(query = "nomina")).occurrences)
        assertEquals(listOf(compra), summary.filtered(MovementFilter(query = "SUPERMERC")).occurrences)
        assertEquals(listOf(nomina), summary.filtered(MovementFilter(type = MovementType.INCOME)).occurrences)
        assertEquals(listOf(compra, sinCategoria), summary.filtered(MovementFilter(nature = MovementNature.VARIABLE)).occurrences)
        assertEquals(listOf(compra), summary.filtered(MovementFilter(categoryId = 3)).occurrences)
        assertEquals(summary, summary.filtered(MovementFilter(query = "  ")))
        assertTrue(summary.filtered(MovementFilter(query = "zzz")).occurrences.isEmpty())
    }

    @Test
    fun filteredSummaryRecomputesTotals() {
        val summary = MonthSummary(
            YearMonth(2027, 3),
            listOf(
                occurrence("Nómina", MovementType.INCOME, MovementNature.FIXED, 2, 1),
                occurrence("Compra", MovementType.EXPENSE, MovementNature.VARIABLE, 3, 2),
            ),
        )
        val onlyExpenses = summary.filtered(MovementFilter(type = MovementType.EXPENSE))
        assertEquals(Money.ZERO, onlyExpenses.totalIncome)
        assertEquals(euros(10), onlyExpenses.totalExpense)
    }

    // ---------- Año ----------

    @Test
    fun yearSummaryAddsUpTwelveMonthsAndComparesWithThePreviousOne() = runTest {
        movements.save(movement(id = 0, title = "Netflix", start = LocalDate(2027, 1, 31), amount = euros(10), categoryId = 1))
        movements.save(
            movement(id = 0, title = "Sueldo", type = MovementType.INCOME, start = LocalDate(2027, 3, 1), amount = euros(2000), categoryId = 2),
        )

        val year = ObserveYearSummaryUseCase(movements, categories)(2027).first()

        assertEquals(12, year.months.size)
        assertEquals(euros(120), year.totalExpense)
        assertEquals(euros(20000), year.totalIncome)
        assertEquals(euros(19880), year.balance)
        assertEquals(euros(10), year.averageExpenseByCategory.single().total)
        // Enero se compara con diciembre del año anterior (sin movimientos todavía).
        assertEquals(euros(10), year.comparison(0)!!.expenseChange)
        // Marzo entra el sueldo respecto a febrero.
        assertEquals(euros(2000), year.comparison(2)!!.incomeChange)
        assertEquals(Money.ZERO, year.comparison(3)!!.incomeChange)
        assertNull(year.comparison(12))
    }

    // ---------- Previsión ----------

    @Test
    fun forecastStartsFromTheBalanceAndSkipsWhatAlreadyHappened() = runTest {
        SetStartingBalanceUseCase(settings)(euros(100))
        movements.save(movement(id = 0, title = "Gym", start = LocalDate(2027, 1, 10), amount = euros(10)))
        movements.save(
            movement(id = 0, title = "Venta", type = MovementType.INCOME, start = LocalDate(2027, 3, 20), recurrence = Recurrence.None, amount = euros(50)),
        )

        val forecast = ObserveForecastUseCase(movements, settings, dateProvider)(months = 3).first()

        assertEquals(euros(100), forecast.startingBalance)
        // Marzo: el gimnasio del día 10 ya pasó; solo cuenta la venta del 20.
        assertEquals(listOf(euros(150), euros(140), euros(130)), forecast.months.map { it.endBalance })
        assertEquals(YearMonth(2027, 3), forecast.months.first().month)
        assertEquals(euros(50), forecast.months.first().net)
        assertEquals(euros(-10), forecast.months[1].net)
    }

    @Test
    fun startingBalanceDefaultsToZero() = runTest {
        assertEquals(Money.ZERO, ObserveStartingBalanceUseCase(settings)().first())
        SetStartingBalanceUseCase(settings)(Money(-2500))
        assertEquals(Money(-2500), ObserveStartingBalanceUseCase(settings)().first())
    }

    // ---------- Parar recurrencia ----------

    @Test
    fun stopRecurrenceKeepsThePastAndEndsTheFuture() = runTest {
        val id = movements.save(movement(id = 0, start = LocalDate(2027, 1, 10)))
        assertTrue(StopRecurrenceUseCase(movements)(id, from = LocalDate(2027, 4, 10)).isSuccess)

        val stopped = movements.getMovement(id)!!
        assertNotNull(stopped.occurrenceDateIn(YearMonth(2027, 3)))
        assertNull(stopped.occurrenceDateIn(YearMonth(2027, 4)))
        assertEquals(LocalDate(2027, 4, 9), (stopped.recurrence as Recurrence.Repeating).until)
    }

    @Test
    fun stopRecurrenceValidatesTheMovement() = runTest {
        val stop = StopRecurrenceUseCase(movements)
        fun Result<*>.error() = (exceptionOrNull() as MovementValidationException).error

        val recurring = movements.save(movement(id = 0, start = LocalDate(2027, 1, 10)))
        val single = movements.save(movement(id = 0, start = LocalDate(2027, 1, 10), recurrence = Recurrence.None))
        assertEquals(MovementError.END_BEFORE_START, stop(recurring, LocalDate(2027, 1, 10)).error())
        assertEquals(MovementError.NOT_RECURRING, stop(single, LocalDate(2027, 5, 1)).error())
        assertEquals(MovementError.NOT_FOUND, stop(999, LocalDate(2027, 5, 1)).error())
    }

    // ---------- Recordatorios ----------

    @Test
    fun remindersListUpcomingExpensesAndBudgetAlerts() = runTest {
        // Hoy es 15/03: el día 17 está dentro de los 3 días; el 20 y el ingreso del 16 no cuentan.
        movements.save(movement(id = 0, title = "Luz", start = LocalDate(2027, 1, 17), amount = euros(10), categoryId = 1))
        movements.save(movement(id = 0, title = "Agua", start = LocalDate(2027, 1, 20), amount = euros(10), categoryId = 1))
        movements.save(
            movement(id = 0, title = "Sueldo", type = MovementType.INCOME, start = LocalDate(2027, 1, 16), amount = euros(900), categoryId = 2),
        )
        movements.save(
            movement(id = 0, title = "Compra", start = LocalDate(2027, 3, 1), recurrence = Recurrence.None, amount = euros(12), categoryId = 1),
        )
        budgets.set(1, euros(20))

        val reminders = ObserveRemindersUseCase(movements, categories, budgets, dateProvider)().first()

        assertEquals(listOf("Luz"), reminders.upcomingPayments.map { it.title })
        assertEquals(LocalDate(2027, 3, 17), reminders.upcomingPayments.single().date)
        // Gasto del mes en la categoría: 10 + 10 + 12 = 32 > 20.
        assertEquals(listOf(1L), reminders.budgetAlerts.map { it.category.id })
        assertTrue(!reminders.isEmpty)
    }

    @Test
    fun remindersLookIntoNextMonthAtTheEndOfTheMonth() = runTest {
        movements.save(movement(id = 0, title = "Alquiler", start = LocalDate(2027, 1, 1), amount = euros(500)))
        val endOfMonth = DateProvider { LocalDate(2027, 3, 30) }
        val reminders = ObserveRemindersUseCase(movements, categories, budgets, endOfMonth)().first()
        assertEquals(listOf(LocalDate(2027, 4, 1)), reminders.upcomingPayments.map { it.date })
        assertTrue(reminders.budgetAlerts.isEmpty())
        assertEquals(Category(1, "Streaming"), categories.items.value.first())
    }
}
