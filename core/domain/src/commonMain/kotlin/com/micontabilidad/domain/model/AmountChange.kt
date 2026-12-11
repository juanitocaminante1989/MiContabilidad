package com.micontabilidad.domain.model

import kotlinx.datetime.LocalDate

/** Importe vigente de un movimiento a partir de [effectiveFrom] (incluida). */
data class AmountChange(
    val effectiveFrom: LocalDate,
    val amount: Money,
)
