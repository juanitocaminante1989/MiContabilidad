package com.micontabilidad.domain.time

import kotlinx.datetime.YearMonth
import kotlinx.datetime.number

private const val MONTHS_PER_YEAR = 12

/** Suma [months] meses (admite negativos). */
fun YearMonth.plusMonths(months: Int): YearMonth {
    val total = year * MONTHS_PER_YEAR + (month.number - 1) + months
    return YearMonth(total.floorDiv(MONTHS_PER_YEAR), total.mod(MONTHS_PER_YEAR) + 1)
}
