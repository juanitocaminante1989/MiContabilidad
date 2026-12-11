package com.micontabilidad.domain

import com.micontabilidad.domain.model.Recurrence
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MovementTest {

    @Test
    fun oneTimeMovementOnlyOccursInItsMonth() {
        val m = movement(start = LocalDate(2027, 3, 10), recurrence = Recurrence.None)
        assertEquals(LocalDate(2027, 3, 10), m.occurrenceDateIn(YearMonth(2027, 3)))
        assertNull(m.occurrenceDateIn(YearMonth(2027, 4)))
    }

    @Test
    fun monthlyMovementClampsDayToShortMonths() {
        val m = movement(start = LocalDate(2027, 1, 31))
        assertEquals(LocalDate(2027, 2, 28), m.occurrenceDateIn(YearMonth(2027, 2)))
        assertEquals(LocalDate(2027, 4, 30), m.occurrenceDateIn(YearMonth(2027, 4)))
        assertNull(m.occurrenceDateIn(YearMonth(2026, 12)))
    }

    @Test
    fun monthlyMovementStopsAfterEndDate() {
        val m = movement(start = LocalDate(2027, 1, 5), recurrence = Recurrence.Monthly(until = LocalDate(2027, 3, 4)))
        assertEquals(LocalDate(2027, 2, 5), m.occurrenceDateIn(YearMonth(2027, 2)))
        assertNull(m.occurrenceDateIn(YearMonth(2027, 3)))
    }

    @Test
    fun amountChangeAppliesFromItsDateOnwards() {
        val m = movement(start = LocalDate(2027, 1, 15), amount = euros(10))
            .withAmountFrom(LocalDate(2027, 4, 1), euros(13))
        assertEquals(euros(10), m.amountAt(m.occurrenceDateIn(YearMonth(2027, 3))!!))
        assertEquals(euros(13), m.amountAt(m.occurrenceDateIn(YearMonth(2027, 4))!!))
        assertEquals(euros(13), m.amountAt(m.occurrenceDateIn(YearMonth(2028, 1))!!))
    }

    @Test
    fun amountChangeOnSameDateReplacesPreviousOne() {
        val m = movement(start = LocalDate(2027, 1, 1))
            .withAmountFrom(LocalDate(2027, 5, 1), euros(12))
            .withAmountFrom(LocalDate(2027, 5, 1), euros(15))
        assertEquals(2, m.amountHistory.size)
        assertEquals(euros(15), m.amountAt(LocalDate(2027, 5, 1)))
    }

    @Test
    fun amountChangeBeforeStartReplacesInitialAmountAndKeepsLaterChanges() {
        val m = movement(start = LocalDate(2027, 2, 1), amount = euros(10))
            .withAmountFrom(LocalDate(2027, 6, 1), euros(20))
            .withAmountFrom(LocalDate(2027, 1, 1), euros(8))
        assertEquals(euros(8), m.amountAt(LocalDate(2027, 2, 1)))
        assertEquals(euros(20), m.amountAt(LocalDate(2027, 6, 1)))
    }

    @Test
    fun movingStartDateDropsChangesThatNoLongerApply() {
        val m = movement(start = LocalDate(2027, 1, 1), amount = euros(10))
            .withAmountFrom(LocalDate(2027, 3, 1), euros(20))
            .withStartDate(LocalDate(2027, 4, 1))
        assertEquals(1, m.amountHistory.size)
        assertEquals(euros(10), m.amountAt(LocalDate(2027, 4, 1)))
    }
}
