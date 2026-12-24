package com.micontabilidad.data

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.data.repository.SqlCategoryRepository
import com.micontabilidad.data.repository.SqlMovementRepository
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SqlRepositoriesTest {

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { AccountingDatabase.Schema.create(it) }
    private val database = AccountingDatabase(driver)
    private val movements = SqlMovementRepository(database, Dispatchers.Unconfined)
    private val categories = SqlCategoryRepository(database, Dispatchers.Unconfined)

    private fun netflix(start: LocalDate, until: LocalDate? = null) = Movement(
        title = "Netflix",
        type = MovementType.EXPENSE,
        nature = MovementNature.FIXED,
        categoryId = 1,
        ledgerId = 1,
        startDate = start,
        recurrence = Recurrence.Monthly(until),
        amountHistory = listOf(AmountChange(start, Money(1299))),
    )

    @Test
    fun defaultCategoriesAreSeeded() = runTest {
        val names = categories.observeCategories().first().map { it.name }
        assertTrue("Streaming" in names && "Supermercados" in names && "Casa" in names)
    }

    @Test
    fun savesAndReadsMovementWithAmountHistory() = runTest {
        val start = LocalDate(2027, 1, 10)
        val id = movements.save(netflix(start).withAmountFrom(LocalDate(2027, 4, 1), Money(1499)))

        val stored = movements.getMovement(id)!!
        assertEquals("Netflix", stored.title)
        assertEquals(2, stored.amountHistory.size)
        assertEquals(Money(1499), stored.amountAt(LocalDate(2027, 5, 10)))

        movements.save(stored.copy(title = "Netflix 4K").withAmount(Money(1799)))
        val updated = movements.getMovement(id)!!
        assertEquals("Netflix 4K", updated.title)
        assertEquals(listOf(AmountChange(start, Money(1799))), updated.amountHistory)
    }

    @Test
    fun filtersMovementsByMonth() = runTest {
        movements.save(netflix(LocalDate(2027, 3, 1), until = LocalDate(2027, 5, 31)))
        movements.save(
            netflix(LocalDate(2027, 8, 20)).copy(title = "Compra", recurrence = Recurrence.None),
        )

        assertTrue(movements.observeMovementsIn(1, YearMonth(2027, 2)).first().isEmpty())
        assertEquals(listOf("Netflix"), movements.observeMovementsIn(1, YearMonth(2027, 4)).first().map { it.title })
        assertTrue(movements.observeMovementsIn(1, YearMonth(2027, 6)).first().isEmpty())
        assertEquals(listOf("Compra"), movements.observeMovementsIn(1, YearMonth(2027, 8)).first().map { it.title })
    }

    @Test
    fun deletesMovement() = runTest {
        val id = movements.save(netflix(LocalDate(2027, 1, 1)))
        movements.delete(id)
        assertNull(movements.getMovement(id))
    }
}
