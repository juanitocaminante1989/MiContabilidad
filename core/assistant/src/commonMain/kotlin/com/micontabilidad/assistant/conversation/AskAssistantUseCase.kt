package com.micontabilidad.assistant.conversation

import com.micontabilidad.domain.model.AppLanguage
import com.micontabilidad.assistant.tool.ToolRegistryFactory
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.ChatMessage
import com.micontabilidad.assistant.model.GenerationRequest
import com.micontabilidad.assistant.model.ModelReply
import com.micontabilidad.assistant.model.ToolCall
import com.micontabilidad.assistant.proposal.AssistantProposal
import com.micontabilidad.assistant.tool.ToolArgumentException
import com.micontabilidad.assistant.tool.ToolOutcome
import com.micontabilidad.assistant.tool.ToolRegistry
import com.micontabilidad.domain.time.DateProvider
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Resultado de un turno: mensajes que se añaden al historial, respuesta final y propuestas pendientes
 * de confirmar.
 */
data class AssistantTurn(
    val newMessages: List<ChatMessage>,
    val reply: String,
    val proposals: List<AssistantProposal>,
)

/**
 * Ejecuta un turno de conversación: envía la pregunta al modelo, ejecuta las herramientas que pide y le
 * devuelve sus resultados hasta que responde con texto. Las herramientas de escritura solo generan
 * propuestas; este caso de uso nunca modifica datos.
 */
class AskAssistantUseCase(
    private val model: LocalLanguageModel,
    private val toolFactory: ToolRegistryFactory,
    private val dateProvider: DateProvider,
) {
    suspend operator fun invoke(
        ledgerId: Long,
        history: List<ChatMessage>,
        userText: String,
        language: AppLanguage = AppLanguage.SPANISH,
    ): Result<AssistantTurn> = runCatching {
        val tools = toolFactory.create(ledgerId)
        val added = mutableListOf<ChatMessage>(ChatMessage.User(userText.trim()))
        val proposals = mutableListOf<AssistantProposal>()
        val systemPrompt = SystemPrompt.build(dateProvider.today(), language)
        repeat(MAX_STEPS) {
            when (val reply = model.generate(GenerationRequest(systemPrompt, history + added, tools.specs))) {
                is ModelReply.Text -> {
                    added += ChatMessage.Assistant(reply.text)
                    return@runCatching AssistantTurn(added, reply.text, proposals)
                }
                is ModelReply.ToolCalls -> {
                    added += ChatMessage.ToolCalls(reply.calls)
                    reply.calls.forEach { call ->
                        added += ChatMessage.ToolResult(call.id, call.name, execute(tools, call, proposals))
                    }
                }
            }
        }
        throw AssistantException(AssistantError.TOO_MANY_STEPS)
    }

    private suspend fun execute(tools: ToolRegistry, call: ToolCall, proposals: MutableList<AssistantProposal>): JsonElement {
        val tool = tools.find(call.name) ?: return error("La herramienta '${call.name}' no existe")
        val outcome = try {
            tool.execute(call.arguments)
        } catch (e: ToolArgumentException) {
            return error(e.message.orEmpty())
        }
        return when (outcome) {
            is ToolOutcome.Data -> outcome.content
            is ToolOutcome.Proposed -> {
                if (proposals.size >= MAX_PROPOSALS_PER_TURN) {
                    return error("Máximo $MAX_PROPOSALS_PER_TURN propuestas por mensaje")
                }
                proposals += outcome.proposal
                buildJsonObject { put("estado", "pendiente_de_confirmacion_por_el_usuario") }
            }
        }
    }

    private fun error(message: String) = buildJsonObject { put("error", message) }

    companion object {
        /** Llamadas al modelo por turno antes de rendirse (evita bucles de herramientas). */
        const val MAX_STEPS = 6
        const val MAX_PROPOSALS_PER_TURN = 3
    }
}
