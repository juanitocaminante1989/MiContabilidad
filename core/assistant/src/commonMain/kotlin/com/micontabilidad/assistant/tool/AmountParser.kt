package com.micontabilidad.assistant.tool

import com.micontabilidad.domain.model.Money

/**
 * Convierte de forma determinista el importe que escribe el modelo a [Money], sin pasar por `Double`.
 * Admite "34", "34,5", "34.50", "1.234,56", "1234.56" y "1.234" (miles). El signo no se admite:
 * el tipo (ingreso o gasto) va aparte.
 */
object AmountParser {

    private val decimalComma = Regex("""^\d{1,3}(\.\d{3})*(,\d{1,2})?$|^\d+(,\d{1,2})?$""")
    private val decimalPoint = Regex("""^\d+\.\d{1,2}$""")
    private val thousandsPoint = Regex("""^\d{1,3}(\.\d{3})+$""")
    private const val MAX_DIGITS = 12

    fun parse(text: String): Money? {
        val clean = text.trim().removeSuffix("€").replace(" ", "").replace(" ", "")
        val normalized = when {
            decimalPoint.matches(clean) -> clean
            thousandsPoint.matches(clean) -> clean.replace(".", "")
            decimalComma.matches(clean) -> clean.replace(".", "").replace(',', '.')
            else -> return null
        }
        val parts = normalized.split('.')
        if (parts[0].length > MAX_DIGITS) return null
        val units = parts[0].toLong()
        val decimals = parts.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0L
        return Money(units * 100 + decimals)
    }
}
