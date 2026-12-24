package com.micontabilidad.assistant.proposal

import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.MovementInput
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import com.micontabilidad.domain.usecase.StopRecurrenceUseCase

/** Resultado de aplicar una propuesta, con lo necesario para deshacerla. */
sealed interface AppliedProposal {
    data class Created(val movementId: Long) : AppliedProposal
    data class Edited(val before: Movement) : AppliedProposal
}

/**
 * Aplica una propuesta que el usuario ha confirmado. Todo pasa por los casos de uso del dominio, con sus
 * validaciones. Una edición con varios cambios se aplica por pasos; si uno falla se restaura el movimiento
 * original, de modo que nunca queda a medias.
 */
class ApplyProposalUseCase(
    private val saveMovement: SaveMovementUseCase,
    private val changeAmountFromDate: ChangeAmountFromDateUseCase,
    private val stopRecurrence: StopRecurrenceUseCase,
    private val repository: MovementRepository,
) {
    suspend operator fun invoke(proposal: AssistantProposal): Result<AppliedProposal> = when (proposal) {
        is AssistantProposal.NewMovement -> saveMovement(proposal.input).map { AppliedProposal.Created(it) }
        is AssistantProposal.EditMovement -> applyEdition(proposal.before, proposal.changes)
    }

    private suspend fun applyEdition(before: Movement, changes: MovementChanges): Result<AppliedProposal> {
        val result = runCatching {
            if (changes.changesDetails) saveMovement(before.detailsInput(changes)).getOrThrow()
            changes.amountChange?.let { changeAmountFromDate(before.id, it.effectiveFrom, it.amount).getOrThrow() }
            changes.stopFrom?.let { stopRecurrence(before.id, it).getOrThrow() }
            AppliedProposal.Edited(before)
        }
        if (result.isFailure) runCatching { repository.save(before) }
        return result
    }

    /** Solo cambia título y categoría: fecha, recurrencia e historial de importes se mantienen. */
    private fun Movement.detailsInput(changes: MovementChanges) = MovementInput(
        id = id,
        ledgerId = ledgerId,
        title = changes.title ?: title,
        type = type,
        nature = nature,
        categoryId = changes.categoryId ?: categoryId,
        date = startDate,
        recurrence = recurrence,
        amount = amountHistory.first().amount,
    )
}

/** Deshace la última propuesta aplicada: borra lo creado o restaura el movimiento original. */
class UndoAppliedProposalUseCase(private val repository: MovementRepository) {
    suspend operator fun invoke(applied: AppliedProposal): Result<Unit> = runCatching {
        when (applied) {
            is AppliedProposal.Created -> repository.delete(applied.movementId)
            is AppliedProposal.Edited -> repository.save(applied.before)
        }
    }
}
