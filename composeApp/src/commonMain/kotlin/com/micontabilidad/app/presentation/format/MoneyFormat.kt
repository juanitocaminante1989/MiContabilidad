package com.micontabilidad.app.presentation.format

import com.micontabilidad.domain.model.Money
import kotlin.math.abs

/** Conversión entre el texto que escribe el usuario y [Money]. Formato español: 1.234,56 €. */
object MoneyFormat {

    private val amountPattern = Regex("""^\d{1,12}([.,]\d{1,2})?$""")

    /** Interpreta "12", "12,5" o "12.50". Devuelve `null` si el texto no es un importe válido. */
    fun parse(text: String): Money? {
        val clean = text.trim().replace(" ", "").removeSuffix("€")
        if (!amountPattern.matches(clean)) return null
        val parts = clean.replace(',', '.').split('.')
        val units = parts[0].toLong()
        val decimals = parts.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0L
        return Money(units * 100 + decimals)
    }

    /** Como [parse], pero admite un signo "-" delante (saldos en negativo). */
    fun parseSigned(text: String): Money? {
        val clean = text.trim()
        return if (clean.startsWith("-")) parse(clean.removePrefix("-"))?.let { -it } else parse(clean)
    }

    /** Texto editable sin separador de miles: "1234,50" o "-0,50". */
    fun toInput(money: Money): String {
        val sign = if (money.cents < 0) "-" else ""
        val absolute = abs(money.cents)
        val units = absolute / 100
        val decimals = absolute % 100
        return if (decimals == 0L) "$sign$units" else "$sign$units,${decimals.toString().padStart(2, '0')}"
    }

    /** Texto para mostrar: "1.234,50 €". */
    fun display(money: Money): String {
        val sign = if (money.cents < 0) "-" else ""
        val absolute = abs(money.cents)
        val units = (absolute / 100).toString().reversed().chunked(3).joinToString(".").reversed()
        val decimals = (absolute % 100).toString().padStart(2, '0')
        return "$sign$units,$decimals €"
    }
}
