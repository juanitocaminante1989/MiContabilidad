package com.micontabilidad.app.presentation.format

import com.micontabilidad.domain.model.AppLanguage
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.number

/** Formatos de fecha en el idioma de la app, independientes de la plataforma. */
object DateFormat {

    private val spanishMonths = listOf(
        "enero", "febrero", "marzo", "abril", "mayo", "junio",
        "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
    )

    private val englishMonths = listOf(
        "january", "february", "march", "april", "may", "june",
        "july", "august", "september", "october", "november", "december",
    )

    /** "Marzo 2027" o "March 2027". */
    fun month(month: YearMonth, language: AppLanguage = AppLanguage.SPANISH): String {
        val names = if (language == AppLanguage.ENGLISH) englishMonths else spanishMonths
        return names[month.month.number - 1].replaceFirstChar { it.uppercase() } + " ${month.year}"
    }

    /** "05/03/2027" (día/mes/año en ambos idiomas). */
    fun date(date: LocalDate): String =
        "${date.day.toString().padStart(2, '0')}/${date.month.number.toString().padStart(2, '0')}/${date.year}"
}
