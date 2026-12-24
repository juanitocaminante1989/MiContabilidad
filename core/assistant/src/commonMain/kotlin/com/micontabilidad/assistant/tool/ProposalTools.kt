package com.micontabilidad.assistant.tool

import com.micontabilidad.assistant.model.ToolSpec
import com.micontabilidad.assistant.proposal.AssistantProposal
import com.micontabilidad.assistant.proposal.MovementChanges
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.MovementInput
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.serialization.json.JsonObject

// Herramientas de escritura: solo crean propuestas. Validan lo que pueden para que el modelo corrija
// la llamada; la validación definitiva la hacen los casos de uso del dominio al aplicar.

private const val REPEAT_NONE = "ninguna"
private const val REPEAT_MONTHLY = "mensual"
private const val REPEAT_EVERY_MONTHS = "cada_n_meses"
private const val REPEAT_WEEKLY = "semanal"

private suspend fun ObserveCategoriesUseCase.requireExists(id: Long) {
    if (invoke().first().none { it.id == id }) {
        throw ToolArgumentException("La categoría $id no existe; usa la herramienta categorias")
    }
}

private fun Money.requirePositive(): Money =
    takeIf { it.isPositive } ?: throw ToolArgumentException("El importe debe ser mayor que cero")

/** Propone el alta de un movimiento. */
class ProposeNewMovementTool(
    private val ledgerId: Long,
    private val observeCategories: ObserveCategoriesUseCase,
    private val dateProvider: DateProvider,
) : AssistantTool {

    override val spec = ToolSpec(
        name = "proponer_alta",
        description = "Propone crear un ingreso o gasto. El usuario debe confirmarlo; no se guarda solo.",
        parameters = parameters {
            string("titulo", "Título corto, p. ej. Mercadona", required = true)
            string("tipo", "Tipo de movimiento", required = true, enum = listOf(TYPE_INCOME, TYPE_EXPENSE))
            string("importe", "Importe en euros, sin signo, p. ej. 34.50", required = true)
            integer("categoria_id", "Id de una categoría existente", required = true)
            string("fecha", "Fecha AAAA-MM-DD; por defecto, hoy")
            string(
                "repeticion",
                "Si se repite; por defecto no",
                enum = listOf(REPEAT_NONE, REPEAT_MONTHLY, REPEAT_EVERY_MONTHS, REPEAT_WEEKLY),
            )
            integer("cada", "Intervalo para cada_n_meses (meses) o semanal (semanas)")
            string("hasta", "Última fecha de la repetición, AAAA-MM-DD")
            boolean("fijo", "true si el importe es fijo; por defecto, true si se repite")
        },
    )

    override suspend fun execute(arguments: JsonObject): ToolOutcome {
        val title = arguments.requireString("titulo")
        val type = arguments.optType("tipo") ?: throw ToolArgumentException("Falta el argumento 'tipo'")
        val amount = (arguments.optAmount("importe") ?: throw ToolArgumentException("Falta el argumento 'importe'"))
            .requirePositive()
        val categoryId = arguments.requireLong("categoria_id").also { observeCategories.requireExists(it) }
        val date = arguments.optDate("fecha") ?: dateProvider.today()
        val recurrence = arguments.recurrence(date)
        val fixed = arguments.optBoolean("fijo") ?: (recurrence != Recurrence.None)
        return ToolOutcome.Proposed(
            AssistantProposal.NewMovement(
                MovementInput(
                    ledgerId = ledgerId,
                    title = title,
                    type = type,
                    nature = if (fixed) MovementNature.FIXED else MovementNature.VARIABLE,
                    categoryId = categoryId,
                    date = date,
                    recurrence = recurrence,
                    amount = amount,
                ),
            ),
        )
    }

    private fun JsonObject.recurrence(start: LocalDate): Recurrence {
        val until = optDate("hasta")
        if (until != null && until < start) throw ToolArgumentException("'hasta' no puede ser anterior a 'fecha'")
        val every = optLong("cada")?.toInt()
        if (every != null && every < 1) throw ToolArgumentException("'cada' debe ser 1 o más")
        return when (optString("repeticion") ?: REPEAT_NONE) {
            REPEAT_NONE -> Recurrence.None
            REPEAT_MONTHLY -> Recurrence.Monthly(until)
            REPEAT_EVERY_MONTHS -> Recurrence.everyMonths(
                every ?: throw ToolArgumentException("Falta 'cada' para cada_n_meses"),
                until,
            )
            REPEAT_WEEKLY -> Recurrence.Weekly(every ?: 1, until)
            else -> throw ToolArgumentException("'repeticion' no es válida")
        }
    }
}

/** Propone editar un movimiento existente: título, categoría, importe desde una fecha o dejar de repetirlo. */
class ProposeMovementEditTool(
    private val ledgerId: Long,
    private val getMovement: GetMovementUseCase,
    private val observeCategories: ObserveCategoriesUseCase,
    private val dateProvider: DateProvider,
) : AssistantTool {

    override val spec = ToolSpec(
        name = "proponer_edicion",
        description = "Propone cambiar un movimiento existente (id de buscar_movimientos). " +
            "El usuario debe confirmarlo. No permite borrar.",
        parameters = parameters {
            integer("movimiento_id", "Id del movimiento", required = true)
            string("titulo", "Nuevo título")
            integer("categoria_id", "Id de la nueva categoría")
            string("importe", "Nuevo importe en euros, sin signo, p. ej. 15.99")
            string(
                "importe_desde",
                "Fecha AAAA-MM-DD desde la que cuenta el nuevo importe; los meses anteriores no cambian. " +
                    "Por defecto, hoy si se repite o su fecha si es puntual",
            )
            string("dejar_de_repetir_desde", "Fecha AAAA-MM-DD desde la que deja de repetirse")
        },
    )

    override suspend fun execute(arguments: JsonObject): ToolOutcome {
        val id = arguments.requireLong("movimiento_id")
        val movement = getMovement(ledgerId, id) ?: throw ToolArgumentException("El movimiento $id no existe")
        val changes = MovementChanges(
            title = arguments.optString("titulo"),
            categoryId = arguments.optLong("categoria_id")?.also { observeCategories.requireExists(it) },
            amountChange = arguments.amountChange(movement),
            stopFrom = arguments.optDate("dejar_de_repetir_desde")?.also { movement.requireCanStopFrom(it) },
        )
        if (changes.isEmpty) throw ToolArgumentException("No se ha indicado ningún cambio")
        return ToolOutcome.Proposed(AssistantProposal.EditMovement(movement, changes))
    }

    private fun JsonObject.amountChange(movement: Movement): AmountChange? {
        val amount = optAmount("importe")?.requirePositive() ?: return null
        val defaultFrom = if (movement.isRecurring) maxOf(dateProvider.today(), movement.startDate) else movement.startDate
        return AmountChange(optDate("importe_desde") ?: defaultFrom, amount)
    }

    private fun Movement.requireCanStopFrom(from: LocalDate) {
        if (!isRecurring) throw ToolArgumentException("El movimiento no se repite")
        if (from.minus(1, DateTimeUnit.DAY) < startDate) {
            throw ToolArgumentException("No puede dejar de repetirse antes de empezar")
        }
    }
}
