package com.micontabilidad.assistant.model

/** Estado del modelo local en este dispositivo. */
sealed interface ModelAvailability {

    data class Unavailable(val reason: UnavailableReason) : ModelAvailability

    /** El dispositivo es compatible pero el modelo aún no está descargado. */
    data class Downloadable(val sizeBytes: Long) : ModelAvailability

    /** @param progress fracción descargada entre 0 y 1, o `null` si no se conoce. */
    data class Downloading(val progress: Float?) : ModelAvailability

    data object Ready : ModelAvailability
}

enum class UnavailableReason {
    /** Todavía no hay motor de inferencia para esta plataforma. */
    NOT_IMPLEMENTED,
    UNSUPPORTED_DEVICE,
    INSUFFICIENT_STORAGE,
}
