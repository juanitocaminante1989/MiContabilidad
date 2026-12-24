package com.micontabilidad.app.presentation.transfer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.CsvImportPreview
import com.micontabilidad.domain.usecase.ExportBackupUseCase
import com.micontabilidad.domain.usecase.ExportCsvUseCase
import com.micontabilidad.domain.usecase.ImportBackupUseCase
import com.micontabilidad.domain.usecase.ImportCsvUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface TransferMessage {
    data object BackupSaved : TransferMessage
    data object CsvSaved : TransferMessage
    data class BackupRestored(val categories: Int, val movements: Int) : TransferMessage
    data class CsvImported(val imported: Int, val duplicates: Int, val ignored: Int) : TransferMessage
    data object NothingToImport : TransferMessage
    data object InvalidBackup : TransferMessage
    data object Failed : TransferMessage
}

data class TransferUiState(
    val year: Int,
    val isBusy: Boolean = false,
    val message: TransferMessage? = null,
    /** Extracto leído y pendiente de que el usuario confirme la importación. */
    val csvPreview: CsvImportPreview? = null,
    /** JSON de una copia leída y pendiente de confirmar, porque sustituye todos los datos. */
    val pendingBackup: String? = null,
)

/** Exportación (copia JSON, CSV anual) e importación (copia JSON, extracto bancario CSV). */
class TransferViewModel(
    private val ledgerId: Long,
    dateProvider: DateProvider,
    private val exportBackup: ExportBackupUseCase,
    private val importBackup: ImportBackupUseCase,
    private val exportCsv: ExportCsvUseCase,
    private val importCsv: ImportCsvUseCase,
) : ViewModel() {

    private val today = dateProvider.today()
    private val _uiState = MutableStateFlow(TransferUiState(year = today.year))
    val uiState: StateFlow<TransferUiState> = _uiState.asStateFlow()

    fun backupFileName() = "micontabilidad-$today.json"

    fun csvFileName() = "micontabilidad-${_uiState.value.year}.csv"

    fun onPreviousYear() = _uiState.update { it.copy(year = it.year - 1) }

    fun onNextYear() = _uiState.update { it.copy(year = it.year + 1) }

    suspend fun backupContent(): String? = runCatching { exportBackup(ledgerId) }.getOrNull()

    suspend fun csvContent(): String? = runCatching { exportCsv(ledgerId, _uiState.value.year) }.getOrNull()

    fun onBackupSaved(saved: Boolean, failedToBuild: Boolean = false) = finishExport(TransferMessage.BackupSaved, saved, failedToBuild)

    fun onCsvSaved(saved: Boolean, failedToBuild: Boolean = false) = finishExport(TransferMessage.CsvSaved, saved, failedToBuild)

    private fun finishExport(message: TransferMessage, saved: Boolean, failedToBuild: Boolean) = _uiState.update {
        when {
            failedToBuild -> it.copy(message = TransferMessage.Failed)
            saved -> it.copy(message = message)
            else -> it // el usuario canceló el selector
        }
    }

    /** Recibe el texto de la copia elegida; queda pendiente hasta que el usuario confirme. */
    fun onBackupFileRead(text: String?) {
        text ?: return
        _uiState.update { it.copy(pendingBackup = text) }
    }

    fun onConfirmRestore() {
        val json = _uiState.value.pendingBackup ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, pendingBackup = null) }
            importBackup(ledgerId, json)
                .onSuccess { counts -> finish(TransferMessage.BackupRestored(counts.categories, counts.movements)) }
                .onFailure { finish(TransferMessage.InvalidBackup) }
        }
    }

    fun onCsvFileRead(text: String?) {
        text ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            runCatching { importCsv.preview(ledgerId, text) }
                .onSuccess { preview ->
                    if (preview.parsed.rows.isEmpty()) finish(TransferMessage.NothingToImport)
                    else _uiState.update { it.copy(isBusy = false, csvPreview = preview) }
                }
                .onFailure { finish(TransferMessage.Failed) }
        }
    }

    fun onConfirmCsvImport() {
        val preview = _uiState.value.csvPreview ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, csvPreview = null) }
            importCsv(ledgerId, preview.newRows)
                .onSuccess { count -> finish(TransferMessage.CsvImported(count, preview.duplicates, preview.parsed.ignored)) }
                .onFailure { finish(TransferMessage.Failed) }
        }
    }

    fun onDismissDialogs() = _uiState.update { it.copy(csvPreview = null, pendingBackup = null) }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }

    private fun finish(message: TransferMessage) = _uiState.update { it.copy(isBusy = false, message = message) }
}
