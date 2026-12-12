package com.micontabilidad.domain.model

import kotlinx.datetime.LocalDate

/** Regla de repetición de un movimiento. */
sealed interface Recurrence {

    /** El movimiento ocurre una única vez, en su fecha. */
    data object None : Recurrence

    /** Reglas que repiten el movimiento hasta [until] (incluida) o sin fin si es `null`. */
    sealed interface Repeating : Recurrence {
        val until: LocalDate?

        fun withUntil(until: LocalDate?): Repeating
    }

    /** Todos los meses desde la fecha de inicio; en meses cortos usa el último día. */
    data class Monthly(override val until: LocalDate? = null) : Repeating {
        override fun withUntil(until: LocalDate?) = copy(until = until)
    }

    /**
     * Cada [months] meses (3 = trimestral, 6 = semestral, 12 = anual...). Para 1 mes se usa [Monthly];
     * usa [Recurrence.everyMonths] para elegir la clase correcta.
     */
    data class EveryMonths(val months: Int, override val until: LocalDate? = null) : Repeating {
        init {
            require(months >= 2) { "Para repetir cada mes usa Recurrence.Monthly" }
        }

        override fun withUntil(until: LocalDate?) = copy(until = until)
    }

    /** Cada [weeks] semanas, el mismo día de la semana que la fecha de inicio. */
    data class Weekly(val weeks: Int = 1, override val until: LocalDate? = null) : Repeating {
        init {
            require(weeks >= 1) { "El intervalo semanal debe ser positivo" }
        }

        override fun withUntil(until: LocalDate?) = copy(until = until)
    }

    companion object {
        fun everyMonths(months: Int, until: LocalDate? = null): Repeating =
            if (months <= 1) Monthly(until) else EveryMonths(months, until)
    }
}
