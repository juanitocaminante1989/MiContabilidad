package com.micontabilidad.app.ui.transfer

import org.koin.core.parameter.parametersOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.platform.FileTransfer
import com.micontabilidad.app.platform.rememberFileTransfer
import com.micontabilidad.app.presentation.transfer.TransferMessage
import com.micontabilidad.app.presentation.transfer.TransferUiState
import com.micontabilidad.app.presentation.transfer.TransferViewModel
import com.micontabilidad.app.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferRoute(
    ledgerId: Long,
    onBack: () -> Unit,
    viewModel: TransferViewModel = koinViewModel(parameters = { parametersOf(ledgerId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val files = rememberFileTransfer()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message.text())
        viewModel.onMessageShown()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.transfer_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.isBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
            BackupSection(
                enabled = !state.isBusy,
                onExport = {
                    scope.launch { exportBackup(viewModel, files) }
                },
                onRestore = { scope.launch { viewModel.onBackupFileRead(files.open()) } },
            )
            CsvSection(
                state = state,
                onPreviousYear = viewModel::onPreviousYear,
                onNextYear = viewModel::onNextYear,
                onExport = { scope.launch { exportCsv(viewModel, files) } },
                onImport = { scope.launch { viewModel.onCsvFileRead(files.open()) } },
            )
        }
    }

    if (state.pendingBackup != null) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissDialogs,
            title = { Text(stringResource(Res.string.restore_confirm_title)) },
            text = { Text(stringResource(Res.string.restore_confirm_text)) },
            confirmButton = { TextButton(onClick = viewModel::onConfirmRestore) { Text(stringResource(Res.string.restore)) } },
            dismissButton = { TextButton(onClick = viewModel::onDismissDialogs) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    state.csvPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::onDismissDialogs,
            title = { Text(stringResource(Res.string.import_confirm_title)) },
            text = {
                Text(
                    stringResource(
                        Res.string.import_confirm_text,
                        preview.newRows.size.toString(),
                        preview.duplicates.toString(),
                        preview.parsed.ignored.toString(),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::onConfirmCsvImport, enabled = preview.newRows.isNotEmpty()) {
                    Text(stringResource(Res.string.import_action))
                }
            },
            dismissButton = { TextButton(onClick = viewModel::onDismissDialogs) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

private suspend fun exportBackup(viewModel: TransferViewModel, files: FileTransfer) {
    val content = viewModel.backupContent()
    if (content == null) viewModel.onBackupSaved(saved = false, failedToBuild = true)
    else viewModel.onBackupSaved(files.save(viewModel.backupFileName(), content))
}

private suspend fun exportCsv(viewModel: TransferViewModel, files: FileTransfer) {
    val content = viewModel.csvContent()
    if (content == null) viewModel.onCsvSaved(saved = false, failedToBuild = true)
    else viewModel.onCsvSaved(files.save(viewModel.csvFileName(), content))
}

@Composable
private fun BackupSection(enabled: Boolean, onExport: () -> Unit, onRestore: () -> Unit) {
    Section(Res.string.backup_section, Res.string.backup_help) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onExport, enabled = enabled, modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.export_backup))
            }
            OutlinedButton(onClick = onRestore, enabled = enabled, modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.restore_backup))
            }
        }
    }
}

@Composable
private fun CsvSection(
    state: TransferUiState,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    Section(Res.string.csv_section, Res.string.csv_export_help) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPreviousYear) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(Res.string.previous_year))
            }
            Text(state.year.toString(), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onNextYear) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(Res.string.next_year))
            }
            Button(onClick = onExport, enabled = !state.isBusy, modifier = Modifier.weight(1f)) {
                Text(stringResource(Res.string.export_csv))
            }
        }
    }
    Section(Res.string.import_section, Res.string.import_help) {
        OutlinedButton(onClick = onImport, enabled = !state.isBusy, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.import_csv))
        }
    }
}

@Composable
private fun Section(
    title: org.jetbrains.compose.resources.StringResource,
    help: org.jetbrains.compose.resources.StringResource,
    content: @Composable () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

private suspend fun TransferMessage.text(): String = when (this) {
    TransferMessage.BackupSaved -> getString(Res.string.msg_backup_saved)
    TransferMessage.CsvSaved -> getString(Res.string.msg_csv_saved)
    is TransferMessage.BackupRestored ->
        getString(Res.string.msg_backup_restored, categories.toString(), movements.toString())
    is TransferMessage.CsvImported ->
        getString(Res.string.msg_csv_imported, imported.toString(), duplicates.toString(), ignored.toString())
    TransferMessage.NothingToImport -> getString(Res.string.msg_nothing_to_import)
    TransferMessage.InvalidBackup -> getString(Res.string.msg_invalid_backup)
    TransferMessage.Failed -> getString(Res.string.msg_failed)
}
