package com.micontabilidad.assistant.model

/** Errores del asistente que la presentación traduce a su estado. */
enum class AssistantError {
    MODEL_UNAVAILABLE,

    /** El modelo encadenó demasiadas llamadas a herramientas sin dar una respuesta. */
    TOO_MANY_STEPS,
}

class AssistantException(val error: AssistantError) : IllegalStateException(error.name)
