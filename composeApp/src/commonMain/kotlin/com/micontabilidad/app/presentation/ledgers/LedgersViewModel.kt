package com.micontabilidad.app.presentation.ledgers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.domain.model.Ledger
import com.micontabilidad.domain.model.LedgerError
import com.micontabilidad.domain.model.LedgerValidationException
import com.micontabilidad.domain.usecase.CreateLedgerUseCase
import com.micontabilidad.domain.usecase.DeleteLedgerUseCase
import com.micontabilidad.domain.usecase.ObserveLedgersUseCase
import com.micontabilidad.domain.usecase.RenameLedgerUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Diálogo abierto sobre el listado. */
sealed interface LedgerDialog {
    data object Create : LedgerDialog
    data class Rename(val ledger: Ledger) : LedgerDialog
    data class Delete(val ledger: Ledger) : LedgerDialog
}

sealed interface LedgersError {
    data class Validation(val error: LedgerError) : LedgersError
    data object Unexpected : LedgersError
}

data class LedgersUiState(
    /** `null` mientras se cargan. */
    val ledgers: List<Ledger>? = null,
    val dialog: LedgerDialog? = null,
    val error: LedgersError? = null,
)

/** Pantalla principal: listado de contabilidades y su alta, cambio de nombre y borrado. */
class LedgersViewModel(
    observeLedgers: ObserveLedgersUseCase,
    private val createLedger: CreateLedgerUseCase,
    private val renameLedger: RenameLedgerUseCase,
    private val deleteLedger: DeleteLedgerUseCase,
) : ViewModel() {

    private val state = MutableStateFlow(LedgersUiState())

    val uiState: StateFlow<LedgersUiState> = combine(observeLedgers(), state) { ledgers, state ->
        state.copy(ledgers = ledgers)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LedgersUiState())

    fun onShowDialog(dialog: LedgerDialog) = state.update { it.copy(dialog = dialog, error = null) }

    fun onDismissDialog() = state.update { it.copy(dialog = null, error = null) }

    fun onNameChange() = state.update { it.copy(error = null) }

    /** Crea o renombra según el diálogo abierto; si el nombre no vale, el diálogo sigue abierto. */
    fun onConfirmName(name: String) {
        val dialog = state.value.dialog
        submit {
            when (dialog) {
                LedgerDialog.Create -> createLedger(name).map { }
                is LedgerDialog.Rename -> renameLedger(dialog.ledger.id, name)
                else -> Result.success(Unit)
            }
        }
    }

    fun onConfirmDelete() {
        val dialog = state.value.dialog as? LedgerDialog.Delete ?: return
        submit { deleteLedger(dialog.ledger.id) }
    }

    private var isSubmitting = false

    private fun submit(action: suspend () -> Result<Unit>) {
        // Evita que un doble toque cree dos contabilidades.
        if (isSubmitting) return
        isSubmitting = true
        viewModelScope.launch {
            action()
                .onSuccess { state.update { it.copy(dialog = null, error = null) } }
                .onFailure { failure ->
                    val error = (failure as? LedgerValidationException)?.let { LedgersError.Validation(it.error) }
                        ?: LedgersError.Unexpected
                    state.update { it.copy(error = error) }
                }
            isSubmitting = false
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
