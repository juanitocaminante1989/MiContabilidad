package com.micontabilidad.assistant.tool

import com.micontabilidad.assistant.model.ToolSpec
import com.micontabilidad.assistant.proposal.AssistantProposal
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Herramienta que el modelo puede invocar. Cada una delega en casos de uso del dominio. */
interface AssistantTool {
    val spec: ToolSpec

    /** Lanza [ToolArgumentException] si los argumentos no son válidos. */
    suspend fun execute(arguments: JsonObject): ToolOutcome
}

sealed interface ToolOutcome {
    /** Datos de solo lectura que se devuelven al modelo. */
    data class Data(val content: JsonElement) : ToolOutcome

    /** Cambio propuesto: no se guarda hasta que el usuario lo confirma. */
    data class Proposed(val proposal: AssistantProposal) : ToolOutcome
}

/** Argumentos inválidos; el mensaje (en español) se devuelve al modelo para que corrija la llamada. */
class ToolArgumentException(message: String) : IllegalArgumentException(message)

/** Crea las herramientas de una contabilidad: el modelo nunca elige sobre cuál trabaja. */
fun interface ToolRegistryFactory {
    fun create(ledgerId: Long): ToolRegistry
}

/** Conjunto de herramientas disponibles para una conversación. */
class ToolRegistry(tools: List<AssistantTool>) {
    private val byName = tools.associateBy { it.spec.name }

    init {
        require(byName.size == tools.size) { "Hay herramientas con el mismo nombre" }
    }

    val specs: List<ToolSpec> = tools.map { it.spec }

    fun find(name: String): AssistantTool? = byName[name]
}
