package com.micontabilidad.assistant.litert

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.tool
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.GenerationRequest
import com.micontabilidad.assistant.model.ModelAvailability
import com.micontabilidad.assistant.model.ModelReply
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * [LocalLanguageModel] sobre LiteRT-LM. El motor se carga la primera vez que se usa (puede tardar
 * unos segundos) y se reutiliza. Cada petición abre una conversación con el historial completo y la
 * llamada automática a herramientas desactivada: las ejecuta `AskAssistantUseCase`.
 *
 * @param backends motores por orden de preferencia (p. ej. GPU y, si falla, CPU).
 */
class LiteRtLanguageModel(
    private val installer: ModelInstaller,
    private val modelFile: () -> File,
    private val backends: List<() -> Backend>,
    private val cacheDir: File?,
    private val maxNumTokens: Int = DEFAULT_MAX_TOKENS,
) : LocalLanguageModel, AutoCloseable {

    private val mutex = Mutex()
    private var engine: Engine? = null
    private var requestCount = 0

    override suspend fun generate(request: GenerationRequest): ModelReply = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (installer.availability.value != ModelAvailability.Ready) {
                throw AssistantException(AssistantError.MODEL_UNAVAILABLE)
            }
            val engine = engine ?: createEngine().also { engine = it }
            val prompt = LiteRtMapping.prompt(request.messages)
            val config = ConversationConfig(
                systemInstruction = Contents.of(request.systemPrompt),
                initialMessages = prompt.history,
                tools = request.tools.map { tool(LiteRtMapping.tool(it)) },
                samplerConfig = SamplerConfig(TOP_K, TOP_P, TEMPERATURE, SEED),
                automaticToolCalling = false,
            )
            engine.createConversation(config).use { conversation ->
                LiteRtMapping.reply(conversation.sendMessage(prompt.next), idPrefix = "call-${++requestCount}")
            }
        }
    }

    private fun createEngine(): Engine {
        var lastError: Throwable? = null
        for (backend in backends) {
            val candidate = Engine(
                EngineConfig(
                    modelPath = modelFile().absolutePath,
                    backend = backend(),
                    maxNumTokens = maxNumTokens,
                    cacheDir = cacheDir?.apply { mkdirs() }?.absolutePath,
                ),
            )
            try {
                candidate.initialize()
                return candidate
            } catch (e: Exception) {
                // Un motor que no llegó a inicializarse lanza al cerrarlo; no debe tapar el error real.
                runCatching { candidate.close() }
                lastError = e
            }
        }
        throw AssistantException(AssistantError.MODEL_UNAVAILABLE).apply { lastError?.let(::initCause) }
    }

    override fun close() {
        engine?.close()
        engine = null
    }

    private companion object {
        const val DEFAULT_MAX_TOKENS = 4096
        const val TOP_K = 40
        const val TOP_P = 0.95
        /** Baja: se buscan respuestas fieles a los datos, no creativas. */
        const val TEMPERATURE = 0.3
        const val SEED = 0
    }
}
