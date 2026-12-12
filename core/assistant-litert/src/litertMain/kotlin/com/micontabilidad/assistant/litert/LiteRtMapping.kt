package com.micontabilidad.assistant.litert

import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.OpenApiTool
import com.micontabilidad.assistant.model.ChatMessage
import com.micontabilidad.assistant.model.ModelReply
import com.micontabilidad.assistant.model.ToolCall
import com.micontabilidad.assistant.model.ToolSpec
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import com.google.ai.edge.litertlm.ToolCall as LiteRtToolCall

/**
 * Traducción entre la conversación del asistente y los tipos de LiteRT-LM. Sin estado ni código
 * nativo, para poder probarla sin el modelo.
 */
internal object LiteRtMapping {

    /** Historial previo y mensaje que hay que enviar ahora (la pregunta o los resultados de herramientas). */
    data class Prompt(val history: List<Message>, val next: Message)

    fun prompt(messages: List<ChatMessage>): Prompt {
        require(messages.isNotEmpty()) { "La conversación está vacía" }
        val last = messages.last()
        // Los resultados de herramientas de un mismo paso se envían juntos en un único mensaje.
        val pendingCount = if (last is ChatMessage.ToolResult) {
            messages.takeLastWhile { it is ChatMessage.ToolResult }.size
        } else {
            1
        }
        val history = groupToolResults(messages.dropLast(pendingCount))
        val next = groupToolResults(messages.takeLast(pendingCount)).single()
        return Prompt(history, next)
    }

    private fun groupToolResults(messages: List<ChatMessage>): List<Message> {
        val result = mutableListOf<Message>()
        val results = mutableListOf<ChatMessage.ToolResult>()
        fun flush() {
            if (results.isNotEmpty()) {
                result += Message.tool(Contents.of(results.map { Content.ToolResponse(it.toolName, it.content.toPlain()) }))
                results.clear()
            }
        }
        messages.forEach { message ->
            when (message) {
                is ChatMessage.ToolResult -> results += message
                else -> {
                    flush()
                    result += message.toLiteRt()
                }
            }
        }
        flush()
        return result
    }

    private fun ChatMessage.toLiteRt(): Message = when (this) {
        is ChatMessage.User -> Message.user(text)
        is ChatMessage.Assistant -> Message.model(text)
        is ChatMessage.ToolCalls -> Message.model(
            Contents.of(emptyList<Content>()),
            calls.map { LiteRtToolCall(it.name, it.arguments.toPlainMap()) },
            emptyMap(),
        )
        is ChatMessage.ToolResult -> Message.tool(Contents.of(Content.ToolResponse(toolName, content.toPlain())))
    }

    /** Respuesta del modelo: llamadas a herramientas si las hay; si no, su texto. */
    fun reply(message: Message, idPrefix: String): ModelReply {
        val calls = message.toolCalls
        if (calls.isNotEmpty()) {
            return ModelReply.ToolCalls(
                calls.mapIndexed { index, call -> ToolCall("$idPrefix-$index", call.name, call.arguments.toJsonObject()) },
            )
        }
        val text = message.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
        return ModelReply.Text(text.trim())
    }

    /** Herramienta declarada al modelo. No se ejecuta dentro de LiteRT-LM: la llamada automática está desactivada. */
    fun tool(spec: ToolSpec): OpenApiTool = object : OpenApiTool {
        override fun getToolDescriptionJsonString(): String = buildJsonObject {
            put("name", spec.name)
            put("description", spec.description)
            put("parameters", spec.parameters)
        }.toString()

        override fun execute(paramsJsonString: String): String =
            throw UnsupportedOperationException("Las herramientas las ejecuta AskAssistantUseCase")
    }

    // JSON de kotlinx.serialization ↔ estructuras planas (Map, List, String, Long, Double, Boolean) de LiteRT-LM.

    fun JsonElement.toPlain(): Any? = when (this) {
        JsonNull -> null
        is JsonObject -> toPlainMap()
        is JsonArray -> map { it.toPlain() }
        is JsonPrimitive -> when {
            isString -> content
            booleanOrNull != null -> booleanOrNull
            longOrNull != null -> longOrNull
            else -> doubleOrNull ?: content
        }
    }

    private fun JsonObject.toPlainMap(): Map<String, Any?> = mapValues { (_, value) -> value.toPlain() }

    fun Map<String, Any?>.toJsonObject(): JsonObject = JsonObject(mapValues { (_, value) -> value.toJson() })

    private fun Any?.toJson(): JsonElement = when (this) {
        null -> JsonNull
        is String -> JsonPrimitive(this)
        is Boolean -> JsonPrimitive(this)
        // Los números enteros pueden llegar como 3.0 (Gson): se normalizan para que los ids sigan siendo enteros.
        is Double -> if (this % 1.0 == 0.0 && kotlin.math.abs(this) < 1e15) JsonPrimitive(toLong()) else JsonPrimitive(this)
        is Float -> toDouble().toJson()
        is Number -> JsonPrimitive(toLong())
        is Map<*, *> -> JsonObject(entries.associate { (key, value) -> key.toString() to value.toJson() })
        is Iterable<*> -> JsonArray(map { it.toJson() })
        else -> JsonPrimitive(toString())
    }
}
