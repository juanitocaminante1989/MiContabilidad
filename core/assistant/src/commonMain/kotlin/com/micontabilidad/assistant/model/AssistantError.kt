package com.micontabilidad.assistant.model

/** Errores del asistente que la presentación traduce a su estado. */
enum class AssistantError {
    MODEL_UNAVAILABLE,

    /** El modelo encadenó demasiadas llamadas a herramientas sin dar una respuesta. */
    TOO_MANY_STEPS,

    /** La descarga del modelo solo se hace con una red sin límite de datos (Wi-Fi). */
    METERED_NETWORK,
    INSUFFICIENT_STORAGE,

    /** La descarga se cortó o el archivo no coincide con el esperado; se puede reintentar. */
    DOWNLOAD_FAILED,
}

class AssistantException(val error: AssistantError) : IllegalStateException(error.name)
