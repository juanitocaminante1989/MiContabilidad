package com.micontabilidad.domain.model

import kotlinx.datetime.YearMonth

/** Previsión de un mes: lo que queda por ingresar y gastar, y el saldo estimado al terminarlo. */
data class ForecastMonth(
    val month: YearMonth,
    val income: Money,
    val expense: Money,
    val endBalance: Money,
) {
    val net: Money get() = income - expense
}

/** Proyección del saldo a partir de [startingBalance] (saldo de hoy) con los movimientos ya registrados. */
data class Forecast(
    val startingBalance: Money,
    val months: List<ForecastMonth>,
)
