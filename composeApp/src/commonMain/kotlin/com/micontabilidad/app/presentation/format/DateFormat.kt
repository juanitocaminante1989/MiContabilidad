package com.micontabilidad.app.presentation.format

import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number

/** Formatos de fecha en español, independientes de la plataforma. */
object DateFormat {

    private val monthNames = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
    )

    /** "Marzo 2027". */
    fun month(month: YearMonth): String =
        monthNames[month.month.number - 1].replaceFirstChar { it.uppercase() } + " ${month.year}"

    /** "05/03/2027". */
    fun date(date: LocalDate): String =
        "${date.day.toString().padStart(2, '0')}/${date.month.number.toString().padStart(2, '0')}/${date.year}"
}
