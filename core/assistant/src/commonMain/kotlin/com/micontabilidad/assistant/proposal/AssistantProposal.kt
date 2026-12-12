package com.micontabilidad.assistant.proposal

import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.usecase.MovementInput
import kotlinx.datetime.LocalDate

/**
 * Cambio que propone el asistente. Nunca se guarda directamente: el usuario lo ve, lo confirma o lo
 * descarta, y al confirmarlo se aplica con [ApplyProposalUseCase] a través de los casos de uso del dominio.
 * La IA no puede borrar movimientos.
 */
sealed interface AssistantProposal {

    /** Alta de un movimiento nuevo. */
    data class NewMovement(val input: MovementInput) : AssistantProposal

    /** Edición de un movimiento existente. [before] permite mostrar el antes y el después, y deshacer. */
    data class EditMovement(val before: Movement, val changes: MovementChanges) : AssistantProposal
}

/**
 * Cambios sobre un movimiento; los campos `null` no cambian.
 * @param amountChange nuevo importe a partir de una fecha: los meses anteriores conservan el suyo.
 * @param stopFrom deja de repetir el movimiento a partir de esta fecha (incluida).
 */
data class MovementChanges(
    val title: String? = null,
    val categoryId: Long? = null,
    val amountChange: AmountChange? = null,
    val stopFrom: LocalDate? = null,
) {
    val isEmpty: Boolean get() = title == null && categoryId == null && amountChange == null && stopFrom == null
    val changesDetails: Boolean get() = title != null || categoryId != null
}
