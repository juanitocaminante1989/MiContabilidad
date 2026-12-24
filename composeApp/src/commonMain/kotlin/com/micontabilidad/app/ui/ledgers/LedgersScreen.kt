package com.micontabilidad.app.ui.ledgers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.presentation.ledgers.LedgerDialog
import com.micontabilidad.app.presentation.ledgers.LedgersError
import com.micontabilidad.app.presentation.ledgers.LedgersUiState
import com.micontabilidad.app.presentation.ledgers.LedgersViewModel
import com.micontabilidad.app.resources.*
import com.micontabilidad.domain.model.Ledger
import com.micontabilidad.domain.model.LedgerError
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun LedgersRoute(
    onOpenLedger: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: LedgersViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LedgersScreen(
        state = state,
        actions = LedgersActions(
            onOpenLedger = onOpenLedger,
            onOpenSettings = onOpenSettings,
            onShowDialog = viewModel::onShowDialog,
            onDismissDialog = viewModel::onDismissDialog,
            onNameChange = viewModel::onNameChange,
            onConfirmName = viewModel::onConfirmName,
            onConfirmDelete = viewModel::onConfirmDelete,
        ),
    )
}

data class LedgersActions(
    val onOpenLedger: (Long) -> Unit,
    val onOpenSettings: () -> Unit,
    val onShowDialog: (LedgerDialog) -> Unit,
    val onDismissDialog: () -> Unit,
    val onNameChange: () -> Unit,
    val onConfirmName: (String) -> Unit,
    val onConfirmDelete: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgersScreen(state: LedgersUiState, actions: LedgersActions) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawer) {
                Text(
                    stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(24.dp),
                )
                NavigationDrawerItem(
                    label = { Text(stringResource(Res.string.settings_title)) },
                    icon = { Icon(Icons.Filled.Settings, null) },
                    selected = false,
                    onClick = {
                        scope.launch { drawer.close() }
                        actions.onOpenSettings()
                    },
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(Res.string.ledgers_title)) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawer.open() } }) {
                            Icon(Icons.Filled.Menu, stringResource(Res.string.open_menu))
                        }
                    },
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { actions.onShowDialog(LedgerDialog.Create) }) {
                    Icon(Icons.Filled.Add, stringResource(Res.string.add_ledger))
                }
            },
        ) { padding ->
            val ledgers = state.ledgers
            when {
                ledgers == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                    CircularProgressIndicator()
                }
                ledgers.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                    Text(stringResource(Res.string.empty_ledgers), modifier = Modifier.padding(24.dp))
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 88.dp),
                ) {
                    items(ledgers, key = { it.id }) { ledger ->
                        LedgerItem(ledger, actions)
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }

    when (val dialog = state.dialog) {
        LedgerDialog.Create -> NameDialog(stringResource(Res.string.add_ledger), "", state.error, actions)
        is LedgerDialog.Rename ->
            NameDialog(stringResource(Res.string.rename_ledger), dialog.ledger.name, state.error, actions)
        is LedgerDialog.Delete -> DeleteDialog(dialog.ledger, state.error, actions)
        null -> Unit
    }
}

@Composable
private fun LedgerItem(ledger: Ledger, actions: LedgersActions) {
    var showMenu by remember { mutableStateOf(false) }
    ListItem(
        modifier = Modifier.clickable { actions.onOpenLedger(ledger.id) },
        headlineContent = { Text(ledger.name) },
        trailingContent = {
            Box {
                IconButton(onClick = { showMenu = true }) {
                    Icon(Icons.Filled.MoreVert, stringResource(Res.string.more_options))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.rename_ledger)) },
                        onClick = { showMenu = false; actions.onShowDialog(LedgerDialog.Rename(ledger)) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.delete)) },
                        onClick = { showMenu = false; actions.onShowDialog(LedgerDialog.Delete(ledger)) },
                    )
                }
            }
        },
    )
}

@Composable
private fun NameDialog(title: String, initialName: String, error: LedgersError?, actions: LedgersActions) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = actions.onDismissDialog,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; actions.onNameChange() },
                label = { Text(stringResource(Res.string.ledger_name)) },
                isError = error != null,
                supportingText = error?.let { { Text(errorText(it)) } },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { actions.onConfirmName(name) }) { Text(stringResource(Res.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissDialog) { Text(stringResource(Res.string.cancel)) }
        },
    )
}

@Composable
private fun DeleteDialog(ledger: Ledger, error: LedgersError?, actions: LedgersActions) {
    AlertDialog(
        onDismissRequest = actions.onDismissDialog,
        title = { Text(stringResource(Res.string.delete_ledger_title, ledger.name)) },
        text = {
            Column {
                Text(stringResource(Res.string.delete_ledger_text))
                error?.let { Text(errorText(it), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = actions.onConfirmDelete) { Text(stringResource(Res.string.delete)) }
        },
        dismissButton = {
            TextButton(onClick = actions.onDismissDialog) { Text(stringResource(Res.string.cancel)) }
        },
    )
}

@Composable
private fun errorText(error: LedgersError): String = stringResource(
    when (error) {
        is LedgersError.Validation -> when (error.error) {
            LedgerError.EMPTY_NAME -> Res.string.error_category_empty
            LedgerError.DUPLICATE_NAME -> Res.string.error_ledger_duplicate
            LedgerError.NOT_FOUND -> Res.string.error_ledger_not_found
        }
        LedgersError.Unexpected -> Res.string.msg_failed
    },
)
