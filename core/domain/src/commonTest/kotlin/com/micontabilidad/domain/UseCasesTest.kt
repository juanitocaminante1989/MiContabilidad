package com.micontabilidad.domain

import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.MovementInput
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import com.micontabilidad.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UseCasesTest {

    private val movements = InMemoryMovementRepository()
    private val categories = object : CategoryRepository {
        override fun observeCategories(): Flow<List<Category>> =
            flowOf(listOf(Category(1, "Streaming"), Category(2, "Nómina"), Category(3, "Supermercados")))
        override suspend fun add(name: String): Long = error("not used")
    }
    private val save = SaveMovementUseCase(movements)
    private val changeAmount = ChangeAmountFromDateUseCase(movements)
    private val summary = ObserveMonthSummaryUseCase(movements, categories)

    private fun input(
        title: String,
        type: MovementType,
        amount: Int,
        date: LocalDate,
        recurrence: Recurrence = Recurrence.Monthly(),
        categoryId: Long = 1,
    ) = MovementInput(
        title = title,
        type = type,
        nature = MovementNature.FIXED,
        categoryId = categoryId,
        date = date,
        recurrence = recurrence,
        amount = euros(amount),
    )

    @Test
    fun summaryAddsRecurringAndFutureOneTimeMovements() = runTest {
        save(input("Nómina", MovementType.INCOME, 2000, LocalDate(2027, 1, 28), categoryId = 2))
        save(input("Netflix", MovementType.EXPENSE, 13, LocalDate(2027, 1, 5)))
        save(input("Compra", MovementType.EXPENSE, 87, LocalDate(2027, 6, 2), Recurrence.None, categoryId = 3))

        val june = summary(YearMonth(2027, 6)).first()
        assertEquals(3, june.occurrences.size)
        assertEquals(euros(2000), june.totalIncome)
        assertEquals(euros(100), june.totalExpense)
        assertEquals(euros(1900), june.balance)
        assertEquals("Supermercados", june.expensesByCategory.first().category?.name)

        val may = summary(YearMonth(2027, 5)).first()
        assertEquals(euros(13), may.totalExpense)
    }

    @Test
    fun changingAmountFromDateKeepsPastMonths() = runTest {
        val id = save(input("Netflix", MovementType.EXPENSE, 13, LocalDate(2027, 1, 5))).getOrThrow()
        changeAmount(id, LocalDate(2027, 3, 1), euros(15)).getOrThrow()

        assertEquals(euros(13), summary(YearMonth(2027, 2)).first().totalExpense)
        assertEquals(euros(15), summary(YearMonth(2027, 3)).first().totalExpense)
    }

    @Test
    fun editingTitleAndBaseAmountKeepsScheduledChanges() = runTest {
        val id = save(input("Netflix", MovementType.EXPENSE, 13, LocalDate(2027, 1, 5))).getOrThrow()
        changeAmount(id, LocalDate(2027, 6, 1), euros(18)).getOrThrow()
        save(input("Netflix Premium", MovementType.EXPENSE, 14, LocalDate(2027, 1, 5)).copy(id = id)).getOrThrow()

        val jan = summary(YearMonth(2027, 1)).first().occurrences.single()
        assertEquals("Netflix Premium", jan.title)
        assertEquals(euros(14), jan.amount)
        assertEquals(euros(18), summary(YearMonth(2027, 7)).first().totalExpense)
    }

    @Test
    fun invalidInputIsRejected() = runTest {
        val blank = save(input(" ", MovementType.EXPENSE, 10, LocalDate(2027, 1, 1)))
        val zero = save(input("Luz", MovementType.EXPENSE, 0, LocalDate(2027, 1, 1)))
        val badEnd = save(
            input("Gym", MovementType.EXPENSE, 30, LocalDate(2027, 5, 1), Recurrence.Monthly(LocalDate(2027, 1, 1))),
        )
        assertEquals(MovementError.EMPTY_TITLE, (blank.exceptionOrNull() as MovementValidationException).error)
        assertEquals(MovementError.NON_POSITIVE_AMOUNT, (zero.exceptionOrNull() as MovementValidationException).error)
        assertTrue(badEnd.exceptionOrNull() is MovementValidationException)
    }
}
