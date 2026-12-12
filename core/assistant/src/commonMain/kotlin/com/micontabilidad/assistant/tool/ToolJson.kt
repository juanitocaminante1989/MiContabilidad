package com.micontabilidad.assistant.tool

import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MovementType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.math.abs

// Lectura de argumentos. Fechas en ISO-8601 ("2027-03-15", "2027-03"), importes en euros como texto.

internal fun JsonObject.optString(name: String): String? =
    (this[name] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.content?.trim()?.takeIf { it.isNotEmpty() }

internal fun JsonObject.requireString(name: String): String =
    optString(name) ?: throw ToolArgumentException("Falta el argumento '$name'")

internal fun JsonObject.optLong(name: String): Long? = optString(name)?.let {
    it.toLongOrNull() ?: throw ToolArgumentException("'$name' debe ser un número entero")
}

internal fun JsonObject.requireLong(name: String): Long =
    optLong(name) ?: throw ToolArgumentException("Falta el argumento '$name'")

internal fun JsonObject.optBoolean(name: String): Boolean? = (this[name] as? JsonPrimitive)?.booleanOrNull

internal fun JsonObject.optDate(name: String): LocalDate? = optString(name)?.let {
    runCatching { LocalDate.parse(it) }.getOrNull()
        ?: throw ToolArgumentException("'$name' debe tener el formato AAAA-MM-DD")
}

internal fun JsonObject.requireDate(name: String): LocalDate =
    optDate(name) ?: throw ToolArgumentException("Falta el argumento '$name'")

internal fun JsonObject.requireMonth(name: String): YearMonth = requireString(name).let {
    runCatching { YearMonth.parse(it) }.getOrNull()
        ?: throw ToolArgumentException("'$name' debe tener el formato AAAA-MM")
}

internal fun JsonObject.optAmount(name: String): Money? = optString(name)?.let {
    AmountParser.parse(it) ?: throw ToolArgumentException("'$name' no es un importe válido; usa euros, p. ej. 34.50")
}

internal fun JsonObject.optType(name: String): MovementType? = when (optString(name)?.lowercase()) {
    null -> null
    TYPE_INCOME -> MovementType.INCOME
    TYPE_EXPENSE -> MovementType.EXPENSE
    else -> throw ToolArgumentException("'$name' debe ser '$TYPE_INCOME' o '$TYPE_EXPENSE'")
}

// Escritura de resultados.

internal const val TYPE_INCOME = "ingreso"
internal const val TYPE_EXPENSE = "gasto"

internal val MovementType.label: String get() = if (this == MovementType.INCOME) TYPE_INCOME else TYPE_EXPENSE

/** Importe en euros con punto decimal ("1234.50"): el modelo no tiene que interpretar formatos locales. */
internal fun Money.toEuroString(): String {
    val sign = if (cents < 0) "-" else ""
    val absolute = abs(cents)
    return "$sign${absolute / CENTS}.${(absolute % CENTS).toString().padStart(2, '0')}"
}

internal fun JsonObjectBuilder.putAmount(key: String, money: Money) = put(key, money.toEuroString())

private const val CENTS = 100

// Esquemas de parámetros.

internal class SchemaBuilder {
    private val properties = mutableListOf<Pair<String, JsonObject>>()
    private val required = mutableListOf<String>()

    fun string(name: String, description: String, required: Boolean = false, enum: List<String>? = null) =
        add(name, "string", description, required, enum)

    fun integer(name: String, description: String, required: Boolean = false) =
        add(name, "integer", description, required, null)

    fun boolean(name: String, description: String, required: Boolean = false) =
        add(name, "boolean", description, required, null)

    private fun add(name: String, type: String, description: String, isRequired: Boolean, enum: List<String>?) {
        properties += name to buildJsonObject {
            put("type", type)
            put("description", description)
            enum?.let { values -> put("enum", buildJsonArray { values.forEach { add(JsonPrimitive(it)) } }) }
        }
        if (isRequired) required += name
    }

    fun build(): JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { properties.forEach { (name, schema) -> put(name, schema) } }
        put("required", buildJsonArray { required.forEach { add(JsonPrimitive(it)) } })
    }
}

internal fun parameters(block: SchemaBuilder.() -> Unit): JsonObject = SchemaBuilder().apply(block).build()

internal fun JsonElement.asString(): String = jsonPrimitive.content
