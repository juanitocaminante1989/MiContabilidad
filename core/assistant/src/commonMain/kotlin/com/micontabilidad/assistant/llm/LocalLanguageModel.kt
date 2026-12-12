package com.micontabilidad.assistant.llm

import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.GenerationRequest
import com.micontabilidad.assistant.model.ModelAvailability
import com.micontabilidad.assistant.model.ModelReply
import com.micontabilidad.assistant.model.UnavailableReason
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Puerto hacia el modelo de lenguaje local. Cada plataforma aporta su implementación
 * (LiteRT-LM en Android y escritorio, Apple Foundation Models en iOS) mediante Koin.
 */
fun interface LocalLanguageModel {
    suspend fun generate(request: GenerationRequest): ModelReply
}

/** Disponibilidad y descarga del modelo, separadas de la generación (segregación de interfaces). */
interface ModelInstaller {
    val availability: StateFlow<ModelAvailability>

    /** Descarga o prepara el modelo; el progreso se refleja en [availability]. */
    suspend fun install()
}

/** Implementación por defecto mientras no haya motor: el asistente se muestra como no disponible. */
class UnavailableLanguageModel : LocalLanguageModel, ModelInstaller {

    private val state = MutableStateFlow<ModelAvailability>(
        ModelAvailability.Unavailable(UnavailableReason.NOT_IMPLEMENTED),
    )

    override val availability: StateFlow<ModelAvailability> = state.asStateFlow()

    override suspend fun install() = Unit

    override suspend fun generate(request: GenerationRequest): ModelReply =
        throw AssistantException(AssistantError.MODEL_UNAVAILABLE)
}
