package com.micontabilidad.domain.csv

import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MovementType
import kotlinx.datetime.LocalDate
import kotlin.math.abs

/** Fila de un extracto bancario lista para convertirse en un movimiento puntual. */
data class ImportedRow(
    val date: LocalDate,
    val title: String,
    val type: MovementType,
    val amount: Money,
)

data class CsvParseResult(
    val rows: List<ImportedRow>,
    /** Filas sin fecha, concepto o importe válidos (cabeceras y totales incluidos). */
    val ignored: Int,
)

/**
 * Interpreta extractos CSV de bancos: detecta el separador y las columnas por su cabecera
 * (fecha, concepto, importe o cargo/abono). Importe negativo = gasto, positivo = ingreso.
 */
object BankCsvParser {

    private val dateHeaders = listOf("fecha", "date")
    private val descriptionHeaders = listOf("concepto", "descripcion", "detalle", "movimiento", "description", "concept", "payee")
    private val amountHeaders = listOf("importe", "amount", "cantidad")
    private val expenseHeaders = listOf("cargo", "debe", "gasto", "debit")
    private val incomeHeaders = listOf("abono", "haber", "ingreso", "credit")

    private class Columns(val date: Int, val description: Int, val amount: Int?, val expense: Int?, val income: Int?)

    fun parse(text: String): CsvParseResult {
        val table = Csv.parse(text)
        if (table.isEmpty()) return CsvParseResult(emptyList(), 0)
        val headerIndex = table.indexOfFirst { row -> row.any { cell -> dateHeaders.any { cell.normalized().contains(it) } } }
        val columns = (if (headerIndex >= 0) columnsFromHeader(table[headerIndex]) else null)
            ?: Columns(date = 0, description = 1, amount = table.first().lastIndex, expense = null, income = null)
        val body = if (headerIndex >= 0) table.drop(headerIndex + 1) else table
        var ignored = if (headerIndex >= 0) headerIndex else 0
        val rows = body.mapNotNull { cells ->
            toRow(cells, columns).also { if (it == null) ignored++ }
        }
        return CsvParseResult(rows, ignored)
    }

    private fun columnsFromHeader(header: List<String>): Columns? {
        fun find(keys: List<String>) = header.indexOfFirst { cell -> keys.any { cell.normalized().contains(it) } }.takeIf { it >= 0 }
        val date = find(dateHeaders) ?: return null
        val description = find(descriptionHeaders) ?: return null
        val amount = find(amountHeaders)
        val expense = find(expenseHeaders)
        val income = find(incomeHeaders)
        if (amount == null && expense == null && income == null) return null
        return Columns(date, description, amount, expense, income)
    }

    private fun toRow(cells: List<String>, columns: Columns): ImportedRow? {
        val date = cells.getOrNull(columns.date)?.let(::parseDate) ?: return null
        val title = cells.getOrNull(columns.description)?.trim().orEmpty().ifEmpty { return null }
        val cents = signedCents(cells, columns) ?: return null
        if (cents == 0L) return null
        return ImportedRow(
            date = date,
            title = title,
            type = if (cents < 0) MovementType.EXPENSE else MovementType.INCOME,
            amount = Money(abs(cents)),
        )
    }

    private fun signedCents(cells: List<String>, columns: Columns): Long? {
        columns.amount?.let { index ->
            cells.getOrNull(index)?.let(::parseAmountCents)?.let { return it }
        }
        val expense = columns.expense?.let { cells.getOrNull(it) }?.let(::parseAmountCents)
        val income = columns.income?.let { cells.getOrNull(it) }?.let(::parseAmountCents)
        return when {
            expense != null && expense != 0L -> -abs(expense)
            income != null && income != 0L -> abs(income)
            else -> null
        }
    }

    /** Admite dd/MM/yyyy, dd-MM-yyyy, dd.MM.yyyy, yyyy-MM-dd y años de dos cifras. */
    fun parseDate(text: String): LocalDate? {
        val clean = text.trim().take(DATE_MAX_LENGTH)
        Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})""").find(clean)?.let { m ->
            return safeDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
        }
        Regex("""^(\d{1,2})[/.-](\d{1,2})[/.-](\d{2,4})""").find(clean)?.let { m ->
            val year = m.groupValues[3].toInt().let { if (it < 100) 2000 + it else it }
            return safeDate(year, m.groupValues[2].toInt(), m.groupValues[1].toInt())
        }
        return null
    }

    /**
     * Interpreta "1.234,56", "1,234.56", "-12,5", "(12,50)" o "12 €" y devuelve céntimos con signo.
     * Con un solo separador seguido de exactamente tres cifras se considera de miles.
     */
    fun parseAmountCents(text: String): Long? {
        var clean = text.trim().replace("€", "").replace(" ", "").replace(" ", "")
        if (clean.isEmpty()) return null
        var negative = false
        if (clean.startsWith("(") && clean.endsWith(")")) {
            negative = true
            clean = clean.substring(1, clean.length - 1)
        }
        if (clean.startsWith("-")) {
            negative = !negative
            clean = clean.removePrefix("-")
        } else if (clean.startsWith("+")) {
            clean = clean.removePrefix("+")
        }
        if (clean.isEmpty() || !clean.all { it.isDigit() || it == ',' || it == '.' }) return null
        val lastComma = clean.lastIndexOf(',')
        val lastDot = clean.lastIndexOf('.')
        val decimalAt = when {
            lastComma >= 0 && lastDot >= 0 -> maxOf(lastComma, lastDot)
            lastComma >= 0 -> lastComma.takeUnless { isThousands(clean, ',') }
            lastDot >= 0 -> lastDot.takeUnless { isThousands(clean, '.') }
            else -> null
        }
        val integerPart = (if (decimalAt != null) clean.substring(0, decimalAt) else clean).filter { it.isDigit() }
        val decimalPart = decimalAt?.let { clean.substring(it + 1) }.orEmpty()
        if (decimalPart.length > 2 || !decimalPart.all { it.isDigit() }) return null
        val units = integerPart.ifEmpty { "0" }.toLongOrNull() ?: return null
        val cents = units * 100 + decimalPart.padEnd(2, '0').toLong()
        return if (negative) -cents else cents
    }

    private fun isThousands(text: String, separator: Char): Boolean {
        val parts = text.split(separator)
        return parts.size > 2 || (parts.size == 2 && parts[1].length == 3 && parts[0].length in 1..3 && parts[0] != "0")
    }

    private fun safeDate(year: Int, month: Int, day: Int): LocalDate? =
        runCatching { LocalDate(year, month, day) }.getOrNull()

    private fun String.normalized(): String = lowercase().trim().map {
        when (it) {
            'á' -> 'a'; 'é' -> 'e'; 'í' -> 'i'; 'ó' -> 'o'; 'ú' -> 'u'; else -> it
        }
    }.joinToString("")

    private const val DATE_MAX_LENGTH = 10
}
