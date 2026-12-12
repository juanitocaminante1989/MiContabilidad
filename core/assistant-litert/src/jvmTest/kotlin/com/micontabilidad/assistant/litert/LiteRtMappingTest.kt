package com.micontabilidad.assistant.litert

import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.Role
import com.micontabilidad.assistant.model.ChatMessage
import com.micontabilidad.assistant.model.ModelReply
import com.micontabilidad.assistant.model.ToolCall
import com.micontabilidad.assistant.model.ToolSpec
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import com.google.ai.edge.litertlm.ToolCall as LiteRtToolCall

class LiteRtMappingTest {

    private val call = ToolCall("c1", "resumen_mes", JsonObject(mapOf("mes" to JsonPrimitive("2027-03"))))

    @Test
    fun userQuestionIsSentAndPreviousTurnsBecomeHistory() {
        val prompt = LiteRtMapping.prompt(
            listOf(ChatMessage.User("hola"), ChatMessage.Assistant("¿Qué tal?"), ChatMessage.User("¿Cuánto gasto?")),
        )

        assertEquals(listOf(Role.USER, Role.MODEL), prompt.history.map { it.role })
        assertEquals(Role.USER, prompt.next.role)
        assertEquals("¿Cuánto gasto?", (prompt.next.contents.contents.single() as Content.Text).text)
    }

    @Test
    fun toolResultsOfOneStepAreSentTogether() {
        val prompt = LiteRtMapping.prompt(
            listOf(
                ChatMessage.User("resumen"),
                ChatMessage.ToolCalls(listOf(call, call.copy(id = "c2", name = "categorias"))),
                ChatMessage.ToolResult("c1", "resumen_mes", buildJsonObject { put("gastos_eur", "50.00") }),
                ChatMessage.ToolResult("c2", "categorias", buildJsonObject { put("total", 3) }),
            ),
        )

        assertEquals(listOf(Role.USER, Role.MODEL), prompt.history.map { it.role })
        assertEquals("resumen_mes", prompt.history[1].toolCalls.first().name)
        assertEquals(Role.TOOL, prompt.next.role)
        val responses = prompt.next.contents.contents.map { it as Content.ToolResponse }
        assertEquals(listOf("resumen_mes", "categorias"), responses.map { it.name })
        assertEquals(mapOf("gastos_eur" to "50.00"), responses[0].response)
        assertEquals(mapOf("total" to 3L), responses[1].response)
    }

    @Test
    fun toolCallsFromTheModelBecomeJsonWithIntegerIds() {
        val message = Message.model(
            Contents.of(emptyList<Content>()),
            listOf(LiteRtToolCall("proponer_edicion", mapOf("movimiento_id" to 3.0, "importe" to "15.99"))),
            emptyMap(),
        )

        val reply = assertIs<ModelReply.ToolCalls>(LiteRtMapping.reply(message, "call-1"))

        val toolCall = reply.calls.single()
        assertEquals("call-1-0", toolCall.id)
        assertEquals("3", toolCall.arguments["movimiento_id"]!!.jsonPrimitive.content)
        assertEquals("15.99", toolCall.arguments["importe"]!!.jsonPrimitive.content)
    }

    @Test
    fun textReplyIsTrimmed() {
        val reply = LiteRtMapping.reply(Message.model("  Has gastado 50 €.  "), "call-1")

        assertEquals(ModelReply.Text("Has gastado 50 €."), reply)
    }

    @Test
    fun toolDescriptionIsAnOpenApiFunction() {
        val spec = ToolSpec("categorias", "Lista las categorías", buildJsonObject { put("type", "object") })

        val json = Json.parseToJsonElement(LiteRtMapping.tool(spec).getToolDescriptionJsonString()).jsonObject

        assertEquals("categorias", json["name"]!!.jsonPrimitive.content)
        assertEquals("object", json["parameters"]!!.jsonObject["type"]!!.jsonPrimitive.content)
    }
}
