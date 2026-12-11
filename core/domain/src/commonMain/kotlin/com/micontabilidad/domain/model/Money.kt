package com.micontabilidad.domain.model

import kotlin.jvm.JvmInline

/**
 * Importe monetario expresado en céntimos para evitar errores de redondeo de coma flotante.
 */
@JvmInline
value class Money(val cents: Long) : Comparable<Money> {

    val isPositive: Boolean get() = cents > 0

    operator fun plus(other: Money): Money = Money(cents + other.cents)

    operator fun minus(other: Money): Money = Money(cents - other.cents)

    operator fun unaryMinus(): Money = Money(-cents)

    override fun compareTo(other: Money): Int = cents.compareTo(other.cents)

    companion object {
        val ZERO = Money(0)
    }
}

fun Iterable<Money>.sum(): Money = fold(Money.ZERO) { acc, money -> acc + money }
