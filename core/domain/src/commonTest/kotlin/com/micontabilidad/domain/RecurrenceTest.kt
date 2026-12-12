package com.micontabilidad.domain

import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.time.plusMonths
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class RecurrenceTest {

    private fun dates(m: com.micontabilidad.domain.model.Movement, year: Int, month: Int) =
        m.occurrenceDatesIn(YearMonth(year, month))

    @Test
    fun weeklyOccursEverySevenDaysWithinTheMonth() {
        val m = movement(start = LocalDate(2027, 3, 1), recurrence = Recurrence.Weekly())
        assertEquals(
            listOf(1, 8, 15, 22, 29).map { LocalDate(2027, 3, it) },
            dates(m, 2027, 3),
        )
        assertEquals(listOf(5, 12, 19, 26).map { LocalDate(2027, 4, it) }, dates(m, 2027, 4))
        assertTrue(dates(m, 2027, 2).isEmpty())
    }

    @Test
    fun weeklyKeepsItsPhaseWhenTheStartIsMonthsAway() {
        val m = movement(start = LocalDate(2026, 12, 28), recurrence = Recurrence.Weekly())
        assertEquals(listOf(4, 11, 18, 25).map { LocalDate(2027, 1, it) }, dates(m, 2027, 1))
    }

    @Test
    fun biweeklyAndEndDate() {
        val m = movement(start = LocalDate(2027, 3, 1), recurrence = Recurrence.Weekly(weeks = 2))
        assertEquals(listOf(1, 15, 29).map { LocalDate(2027, 3, it) }, dates(m, 2027, 3))
        assertEquals(listOf(12, 26).map { LocalDate(2027, 4, it) }, dates(m, 2027, 4))
        val ended = m.copy(recurrence = Recurrence.Weekly(weeks = 2, until = LocalDate(2027, 3, 15)))
        assertEquals(listOf(1, 15).map { LocalDate(2027, 3, it) }, dates(ended, 2027, 3))
    }

    @Test
    fun quarterlyOnlyOccursEveryThreeMonths() {
        val m = movement(start = LocalDate(2027, 1, 31), recurrence = Recurrence.everyMonths(3))
        assertEquals(listOf(LocalDate(2027, 1, 31)), dates(m, 2027, 1))
        assertTrue(dates(m, 2027, 2).isEmpty())
        assertTrue(dates(m, 2027, 3).isEmpty())
        assertEquals(listOf(LocalDate(2027, 4, 30)), dates(m, 2027, 4))
        assertEquals(listOf(LocalDate(2027, 7, 31)), dates(m, 2027, 7))
        assertTrue(dates(m, 2026, 10).isEmpty())
    }

    @Test
    fun yearlyOnFebruary29FallsBackToTheLastDay() {
        val m = movement(start = LocalDate(2028, 2, 29), recurrence = Recurrence.everyMonths(12))
        assertEquals(listOf(LocalDate(2029, 2, 28)), dates(m, 2029, 2))
        assertEquals(listOf(LocalDate(2032, 2, 29)), dates(m, 2032, 2))
        assertTrue(dates(m, 2029, 3).isEmpty())
    }

    @Test
    fun oneMonthIntervalIsMonthly() {
        assertIs<Recurrence.Monthly>(Recurrence.everyMonths(1))
        assertIs<Recurrence.EveryMonths>(Recurrence.everyMonths(6))
        assertFailsWith<IllegalArgumentException> { Recurrence.EveryMonths(1) }
        assertFailsWith<IllegalArgumentException> { Recurrence.Weekly(0) }
    }

    @Test
    fun withUntilOnlyAffectsRepeatingMovements() {
        val repeating = movement(recurrence = Recurrence.everyMonths(3)).withUntil(LocalDate(2027, 12, 31))
        assertEquals(LocalDate(2027, 12, 31), (repeating.recurrence as Recurrence.Repeating).until)
        val single = movement(recurrence = Recurrence.None)
        assertEquals(single, single.withUntil(LocalDate(2027, 12, 31)))
    }

    @Test
    fun plusMonthsCrossesYears() {
        assertEquals(YearMonth(2028, 2), YearMonth(2027, 11).plusMonths(3))
        assertEquals(YearMonth(2026, 12), YearMonth(2027, 1).plusMonths(-1))
        assertEquals(YearMonth(2026, 1), YearMonth(2027, 1).plusMonths(-12))
    }
}
