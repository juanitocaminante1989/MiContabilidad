package com.micontabilidad.domain.model

import kotlinx.datetime.LocalDate

/** Regla de repetición de un movimiento. */
sealed interface Recurrence {

    /** El movimiento ocurre una única vez, en su fecha. */
    data object None : Recurrence

    /**
     * El movimiento se repite todos los meses desde su fecha de inicio.
     * @param until última fecha (incluida) en la que se repite, o `null` si no tiene fin.
     */
    data class Monthly(val until: LocalDate? = null) : Recurrence
}
