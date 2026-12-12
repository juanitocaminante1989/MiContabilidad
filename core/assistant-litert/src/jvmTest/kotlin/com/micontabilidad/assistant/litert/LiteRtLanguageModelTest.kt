package com.micontabilidad.assistant.litert

import com.google.ai.edge.litertlm.Backend
import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.ChatMessage
import com.micontabilidad.assistant.model.GenerationRequest
import com.micontabilidad.assistant.model.ModelAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LiteRtLanguageModelTest {

    private class FixedInstaller(value: ModelAvailability) : ModelInstaller {
        override val availability: StateFlow<ModelAvailability> = MutableStateFlow(value)
        override suspend fun install() = Unit
    }

    private val request = GenerationRequest("Eres un asistente", listOf(ChatMessage.User("hola")), emptyList())
    private val dir: File = Files.createTempDirectory("modelos").toFile()

    @Test
    fun modelNotReadyIsUnavailable() = runTest {
        val model = LiteRtLanguageModel(
            installer = FixedInstaller(ModelAvailability.Downloadable(1)),
            modelFile = { File(dir, "no-existe.litertlm") },
            backends = listOf({ Backend.CPU() }),
            cacheDir = null,
        )

        val error = assertFailsWith<AssistantException> { model.generate(request) }

        assertEquals(AssistantError.MODEL_UNAVAILABLE, error.error)
    }

    @Test
    fun invalidModelFileFailsOnEveryBackendAndReportsUnavailable() = runTest {
        val broken = File(dir, "roto.litertlm").apply { writeBytes(ByteArray(1024) { 7 }) }
        val model = LiteRtLanguageModel(
            installer = FixedInstaller(ModelAvailability.Ready),
            modelFile = { broken },
            backends = listOf({ Backend.CPU() }),
            cacheDir = File(dir, "cache"),
        )

        val error = assertFailsWith<AssistantException> { model.generate(request) }

        assertEquals(AssistantError.MODEL_UNAVAILABLE, error.error)
    }
}
