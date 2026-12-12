package com.micontabilidad.app.presentation.assistant

import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.ModelAvailability
import com.micontabilidad.assistant.model.UnavailableReason
import com.micontabilidad.assistant.proposal.AssistantProposal
import com.micontabilidad.domain.model.MovementError

/** Mensaje visible de la conversación (las llamadas a herramientas no se muestran). */
sealed interface ConversationItem {
    data class User(val text: String) : ConversationItem
    data class Assistant(val text: String) : ConversationItem
}

/** Propuesta pendiente de que el usuario la confirme o la descarte. */
data class PendingProposal(val id: Long, val proposal: AssistantProposal)

sealed interface AssistantUiError {
    data object ModelUnavailable : AssistantUiError
    data object NoAnswer : AssistantUiError

    /** No se pudo descargar el modelo: red con límite de datos, falta de espacio o descarga fallida. */
    data class Installation(val error: AssistantError) : AssistantUiError
    data class Validation(val error: MovementError) : AssistantUiError
    data object Unexpected : AssistantUiError
}

data class AssistantUiState(
    val availability: ModelAvailability = ModelAvailability.Unavailable(UnavailableReason.NOT_IMPLEMENTED),
    val conversation: List<ConversationItem> = emptyList(),
    val proposals: List<PendingProposal> = emptyList(),
    /** Nombre de cada categoría por id, para mostrar las propuestas. */
    val categoryNames: Map<Long, String> = emptyMap(),
    /** Hay una propuesta aplicada que se puede deshacer. */
    val canUndo: Boolean = false,
    val isThinking: Boolean = false,
    val error: AssistantUiError? = null,
) {
    val canSend: Boolean get() = availability == ModelAvailability.Ready && !isThinking
}
