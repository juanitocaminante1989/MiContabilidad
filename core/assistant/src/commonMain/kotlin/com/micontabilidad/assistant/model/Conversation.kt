package com.micontabilidad.assistant.model

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

/** Mensaje de la conversación tal y como se envía al modelo. */
sealed interface ChatMessage {
    data class User(val text: String) : ChatMessage
    data class Assistant(val text: String) : ChatMessage

    /** El modelo pide ejecutar una o varias herramientas. */
    data class ToolCalls(val calls: List<ToolCall>) : ChatMessage

    /** Resultado de una herramienta, que se devuelve al modelo. */
    data class ToolResult(val callId: String, val toolName: String, val content: JsonElement) : ChatMessage
}

/** Llamada a una herramienta. [arguments] llega como JSON y se valida en cada herramienta. */
data class ToolCall(val id: String, val name: String, val arguments: JsonObject)

/**
 * Descripción de una herramienta para el modelo.
 * @param parameters esquema JSON (subconjunto de JSON Schema) de los argumentos.
 */
data class ToolSpec(val name: String, val description: String, val parameters: JsonObject)

/** Petición de generación: instrucciones, historial y herramientas disponibles. */
data class GenerationRequest(
    val systemPrompt: String,
    val messages: List<ChatMessage>,
    val tools: List<ToolSpec>,
)

/** Respuesta del modelo: texto final para el usuario o llamadas a herramientas. */
sealed interface ModelReply {
    data class Text(val text: String) : ModelReply
    data class ToolCalls(val calls: List<ToolCall>) : ModelReply
}
