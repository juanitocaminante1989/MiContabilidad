package com.micontabilidad.domain.csv

/** Lectura y escritura mínima de CSV (comillas dobles, saltos de línea dentro de campos). */
object Csv {

    private val delimiters = listOf(';', ',', '\t')

    /** Elige el separador más frecuente en la primera línea con contenido (fuera de comillas). */
    fun detectDelimiter(text: String): Char {
        val line = text.removePrefix(BOM).lineSequence().firstOrNull { it.isNotBlank() } ?: return ';'
        val unquoted = buildString {
            var inQuotes = false
            for (c in line) {
                if (c == '"') inQuotes = !inQuotes else if (!inQuotes) append(c)
            }
        }
        return delimiters.maxBy { d -> unquoted.count { it == d } }.takeIf { d -> unquoted.any { it == d } } ?: ';'
    }

    fun parse(text: String, delimiter: Char = detectDelimiter(text)): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var index = 0
        val input = text.removePrefix(BOM)

        fun endField() {
            row.add(field.toString())
            field.clear()
        }

        fun endRow() {
            endField()
            if (row.any { it.isNotBlank() }) rows.add(row)
            row = mutableListOf()
        }

        while (index < input.length) {
            val c = input[index]
            when {
                inQuotes && c == '"' && input.getOrNull(index + 1) == '"' -> {
                    field.append('"')
                    index++
                }
                c == '"' -> inQuotes = !inQuotes
                inQuotes -> field.append(c)
                c == delimiter -> endField()
                c == '\n' -> endRow()
                c == '\r' -> Unit
                else -> field.append(c)
            }
            index++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    /** Escribe [rows] con fin de línea `\r\n` y comillas solo donde hacen falta. */
    fun format(rows: List<List<String>>, delimiter: Char = ';'): String =
        rows.joinToString(separator = "\r\n", postfix = "\r\n") { row ->
            row.joinToString(delimiter.toString()) { escape(it, delimiter) }
        }

    private fun escape(value: String, delimiter: Char): String {
        val needsQuotes = value.any { it == delimiter || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuotes) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }

    const val BOM = "﻿"
}
