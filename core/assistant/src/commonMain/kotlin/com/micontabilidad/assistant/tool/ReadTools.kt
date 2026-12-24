package com.micontabilidad.assistant.tool

import com.micontabilidad.assistant.model.ToolSpec
import com.micontabilidad.domain.model.BudgetState
import com.micontabilidad.domain.model.CategoryTotal
import com.micontabilidad.domain.model.MovementFilter
import com.micontabilidad.domain.model.MovementOccurrence
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.ObserveForecastUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.ObserveYearSummaryUseCase
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Herramientas de solo lectura. Devuelven datos ya calculados por el dominio:
// el modelo cita cifras, nunca las suma ni las recalcula.

/** Totales de un mes, desglose por categoría y estado de los presupuestos. */
class MonthSummaryTool(private val ledgerId: Long, private val observeMonthSummary: ObserveMonthSummaryUseCase) : AssistantTool {

    override val spec = ToolSpec(
        name = "resumen_mes",
        description = "Ingresos, gastos, balance, desglose por categoría y presupuestos de un mes.",
        parameters = parameters { string("mes", "Mes en formato AAAA-MM", required = true) },
    )

    override suspend fun execute(arguments: JsonObject): ToolOutcome {
        val summary = observeMonthSummary(ledgerId, arguments.requireMonth("mes")).first()
        return ToolOutcome.Data(
            buildJsonObject {
                put("mes", summary.month.toString())
                putAmount("ingresos_eur", summary.totalIncome)
                putAmount("gastos_eur", summary.totalExpense)
                putAmount("balance_eur", summary.balance)
                put("gastos_por_categoria", summary.expensesByCategory.toJson())
                put("ingresos_por_categoria", summary.incomesByCategory.toJson())
                put(
                    "presupuestos",
                    buildJsonArray {
                        summary.budgets.forEach { budget ->
                            add(
                                buildJsonObject {
                                    put("categoria", budget.category.name)
                                    putAmount("limite_eur", budget.limit)
                                    putAmount("gastado_eur", budget.spent)
                                    put("porcentaje", budget.percent)
                                    put("estado", budget.state.label)
                                },
                            )
                        }
                    },
                )
            },
        )
    }

    private val BudgetState.label: String
        get() = when (this) {
            BudgetState.OK -> "ok"
            BudgetState.NEAR -> "cerca_del_limite"
            BudgetState.EXCEEDED -> "superado"
        }
}

/** Totales de un año, mes a mes, con el gasto total y medio por categoría. */
class YearSummaryTool(private val ledgerId: Long, private val observeYearSummary: ObserveYearSummaryUseCase) : AssistantTool {

    override val spec = ToolSpec(
        name = "resumen_anual",
        description = "Totales de un año, cada mes y gasto total y medio mensual por categoría.",
        parameters = parameters { integer("anio", "Año, p. ej. 2027", required = true) },
    )

    override suspend fun execute(arguments: JsonObject): ToolOutcome {
        val year = arguments.requireLong("anio").toInt()
        val summary = observeYearSummary(ledgerId, year).first()
        return ToolOutcome.Data(
            buildJsonObject {
                put("anio", year)
                putAmount("ingresos_eur", summary.totalIncome)
                putAmount("gastos_eur", summary.totalExpense)
                putAmount("balance_eur", summary.balance)
                put("gastos_por_categoria", summary.expensesByCategory.toJson())
                put("gasto_medio_mensual_por_categoria", summary.averageExpenseByCategory.toJson())
                put(
                    "meses",
                    buildJsonArray {
                        summary.months.forEach { month ->
                            add(
                                buildJsonObject {
                                    put("mes", month.month.toString())
                                    putAmount("ingresos_eur", month.totalIncome)
                                    putAmount("gastos_eur", month.totalExpense)
                                    putAmount("balance_eur", month.balance)
                                },
                            )
                        }
                    },
                )
            },
        )
    }
}

/** Movimientos de un mes que cumplen un filtro. Devuelve el id que necesitan las propuestas de edición. */
class SearchMovementsTool(private val ledgerId: Long, private val observeMonthSummary: ObserveMonthSummaryUseCase) : AssistantTool {

    override val spec = ToolSpec(
        name = "buscar_movimientos",
        description = "Lista los movimientos de un mes (con su id), filtrando por texto, tipo o categoría.",
        parameters = parameters {
            string("mes", "Mes en formato AAAA-MM", required = true)
            string("texto", "Texto a buscar en el título o la categoría")
            string("tipo", "Tipo de movimiento", enum = listOf(TYPE_INCOME, TYPE_EXPENSE))
            integer("categoria_id", "Id de la categoría (ver herramienta categorias)")
        },
    )

    override suspend fun execute(arguments: JsonObject): ToolOutcome {
        val filter = MovementFilter(
            query = arguments.optString("texto").orEmpty(),
            type = arguments.optType("tipo"),
            categoryId = arguments.optLong("categoria_id"),
        )
        val occurrences = observeMonthSummary(ledgerId, arguments.requireMonth("mes")).first().filtered(filter).occurrences
        return ToolOutcome.Data(
            buildJsonObject {
                put("total_encontrados", occurrences.size)
                put("movimientos", JsonArray(occurrences.take(MAX_RESULTS).map { it.toJson() }))
            },
        )
    }

    private fun MovementOccurrence.toJson() = buildJsonObject {
        put("id", movementId)
        put("titulo", title)
        put("tipo", type.label)
        put("fecha", date.toString())
        putAmount("importe_eur", amount)
        put("categoria", category?.name)
        put("recurrente", isRecurring)
    }

    private companion object {
        const val MAX_RESULTS = 50
    }
}

/** Previsión del saldo de los próximos meses a partir del saldo actual indicado por el usuario. */
class ForecastTool(private val ledgerId: Long, private val observeForecast: ObserveForecastUseCase) : AssistantTool {

    override val spec = ToolSpec(
        name = "prevision_saldo",
        description = "Previsión del saldo al final de cada uno de los próximos meses (por defecto 12).",
        parameters = parameters { integer("meses", "Número de meses, de 1 a 24") },
    )

    override suspend fun execute(arguments: JsonObject): ToolOutcome {
        val months = (arguments.optLong("meses") ?: ObserveForecastUseCase.DEFAULT_MONTHS.toLong())
            .toInt().coerceIn(1, MAX_MONTHS)
        val forecast = observeForecast(ledgerId, months).first()
        return ToolOutcome.Data(
            buildJsonObject {
                putAmount("saldo_actual_eur", forecast.startingBalance)
                put(
                    "meses",
                    buildJsonArray {
                        forecast.months.forEach { month ->
                            add(
                                buildJsonObject {
                                    put("mes", month.month.toString())
                                    putAmount("ingresos_pendientes_eur", month.income)
                                    putAmount("gastos_pendientes_eur", month.expense)
                                    putAmount("saldo_final_eur", month.endBalance)
                                },
                            )
                        }
                    },
                )
            },
        )
    }

    private companion object {
        const val MAX_MONTHS = 24
    }
}

/** Categorías existentes con su id: el modelo solo puede usar estos ids al proponer cambios. */
class CategoriesTool(private val observeCategories: ObserveCategoriesUseCase) : AssistantTool {

    override val spec = ToolSpec(
        name = "categorias",
        description = "Lista las categorías con su id.",
        parameters = parameters { },
    )

    override suspend fun execute(arguments: JsonObject): ToolOutcome = ToolOutcome.Data(
        buildJsonArray {
            observeCategories().first().forEach { category ->
                add(
                    buildJsonObject {
                        put("id", category.id)
                        put("nombre", category.name)
                    },
                )
            }
        },
    )
}

private fun List<CategoryTotal>.toJson() = buildJsonArray {
    forEach { total ->
        add(
            buildJsonObject {
                put("categoria", total.category?.name ?: "Sin categoría")
                putAmount("total_eur", total.total)
            },
        )
    }
}
