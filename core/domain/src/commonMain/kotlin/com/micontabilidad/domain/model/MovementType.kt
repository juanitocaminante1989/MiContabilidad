package com.micontabilidad.domain.model

/** Indica si un movimiento suma (ingreso) o resta (gasto) al balance. */
enum class MovementType { INCOME, EXPENSE }

/** Un movimiento fijo tiene un importe estable; uno variable cambia de un mes a otro. */
enum class MovementNature { FIXED, VARIABLE }
