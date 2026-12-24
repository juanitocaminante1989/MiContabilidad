package com.micontabilidad.domain

import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.BudgetProgress
import com.micontabilidad.domain.model.BudgetState
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.CategoryError
import com.micontabilidad.domain.model.CategoryValidationException
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.MovementValidationException
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.usecase.AddCategoryUseCase
import com.micontabilidad.domain.usecase.DeleteCategoryUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.RemoveBudgetUseCase
import com.micontabilidad.domain.usecase.SetBudgetUseCase
import com.micontabilidad.domain.usecase.UpdateCategoryUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CategoryAndBudgetTest {

    private val categories = InMemoryCategoryRepository()
    private val budgets = InMemoryBudgetRepository()
    private val movements = InMemoryMovementRepository()

    private fun Result<*>.categoryError() = (exceptionOrNull() as CategoryValidationException).error

    @Test
    fun addCategoryTrimsAndRejectsBlankOrDuplicatedNames() = runTest {
        val add = AddCategoryUseCase(categories)
        val id = add("  Gimnasio ", color = 0xFF112233).getOrThrow()
        assertEquals(Category(id, "Gimnasio", 0xFF112233), categories.items.value.last())
        assertEquals(CategoryError.EMPTY_NAME, add("   ").categoryError())
        assertEquals(CategoryError.DUPLICATE_NAME, add("streaming").categoryError())
    }

    @Test
    fun updateCategoryAllowsKeepingItsOwnNameButNotTakingAnotherOne() = runTest {
        val update = UpdateCategoryUseCase(categories)
        assertTrue(update(1, "STREAMING", 0xFF0000FF).isSuccess)
        assertEquals(Category(1, "STREAMING", 0xFF0000FF), categories.items.value.first { it.id == 1L })
        assertEquals(CategoryError.DUPLICATE_NAME, update(1, "Nómina", null).categoryError())
        assertEquals(CategoryError.NOT_FOUND, update(99, "X", null).categoryError())
    }

    @Test
    fun deleteCategoryNeedsAnExistingDifferentReplacement() = runTest {
        val delete = DeleteCategoryUseCase(categories)
        assertEquals(CategoryError.INVALID_REPLACEMENT, delete(1, reassignTo = 1).categoryError())
        assertEquals(CategoryError.INVALID_REPLACEMENT, delete(1, reassignTo = 99).categoryError())
        assertEquals(CategoryError.NOT_FOUND, delete(99, reassignTo = 1).categoryError())
        assertTrue(delete(1, reassignTo = 2).isSuccess)
        assertEquals(1L to 2L, categories.lastReassignment)
        assertTrue(categories.items.value.none { it.id == 1L })
    }

    @Test
    fun budgetStateDependsOnTheConsumedPercentage() {
        val category = Category(1, "Ocio")
        fun state(spent: Int) = BudgetProgress(category, euros(100), euros(spent)).state
        assertEquals(BudgetState.OK, state(79))
        assertEquals(BudgetState.NEAR, state(80))
        assertEquals(BudgetState.NEAR, state(100))
        assertEquals(BudgetState.EXCEEDED, state(101))
        assertEquals(euros(-1), BudgetProgress(category, euros(100), euros(101)).remaining)
    }

    @Test
    fun setBudgetRejectsNonPositiveLimits() = runTest {
        val set = SetBudgetUseCase(budgets)
        val error = (set(1, 1, Money.ZERO).exceptionOrNull() as MovementValidationException).error
        assertEquals(MovementError.NON_POSITIVE_AMOUNT, error)
        assertTrue(set(1, 1, euros(50)).isSuccess)
        assertTrue(set(1, 1, euros(70)).isSuccess)
        assertEquals(listOf(Budget(1, euros(70))), budgets.items.value)
        RemoveBudgetUseCase(budgets)(1, 1)
        assertTrue(budgets.items.value.isEmpty())
    }

    @Test
    fun monthSummaryReportsBudgetProgressAndAlerts() = runTest {
        movements.save(movement(id = 0, title = "Netflix", start = LocalDate(2027, 3, 5), amount = euros(15), categoryId = 1))
        movements.save(
            movement(id = 0, title = "Cine", start = LocalDate(2027, 3, 9), recurrence = Recurrence.None, amount = euros(10), categoryId = 1),
        )
        movements.save(
            movement(id = 0, title = "Compra", start = LocalDate(2027, 3, 9), recurrence = Recurrence.None, amount = euros(90), categoryId = 3),
        )
        movements.save(
            movement(id = 0, title = "Sueldo", type = MovementType.INCOME, start = LocalDate(2027, 3, 1), amount = euros(1000), categoryId = 2),
        )
        budgets.set(1, 1, euros(20))
        budgets.set(1, 3, euros(200))
        budgets.set(1, 2, euros(10)) // los ingresos no consumen presupuesto

        val summary = ObserveMonthSummaryUseCase(movements, categories, budgets)(1, YearMonth(2027, 3)).first()

        val streaming = summary.budgets.first { it.category.id == 1L }
        assertEquals(euros(25), streaming.spent)
        assertEquals(BudgetState.EXCEEDED, streaming.state)
        assertEquals(BudgetState.OK, summary.budgets.first { it.category.id == 3L }.state)
        assertEquals(Money.ZERO, summary.budgets.first { it.category.id == 2L }.spent)
        assertEquals(listOf(1L), summary.budgetAlerts.map { it.category.id })
        assertEquals(streaming.category, summary.budgets.first().category) // ordenados por consumo
    }

    @Test
    fun budgetOfADeletedCategoryIsIgnored() = runTest {
        budgets.set(1, 42, euros(10))
        val summary = ObserveMonthSummaryUseCase(movements, categories, budgets)(1, YearMonth(2027, 3)).first()
        assertTrue(summary.budgets.isEmpty())
    }
}
