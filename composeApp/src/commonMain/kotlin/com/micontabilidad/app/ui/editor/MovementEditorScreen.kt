package com.micontabilidad.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.presentation.editor.EditorError
import com.micontabilidad.app.presentation.editor.MovementEditorUiState
import com.micontabilidad.app.presentation.editor.RecurrenceFrequency
import com.micontabilidad.app.presentation.editor.MovementEditorViewModel
import com.micontabilidad.app.presentation.format.DateFormat
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.app.resources.Res
import com.micontabilidad.app.resources.*
import com.micontabilidad.app.resources.amount
import com.micontabilidad.app.resources.amount_history
import com.micontabilidad.app.resources.apply_change
import com.micontabilidad.app.resources.back
import com.micontabilidad.app.resources.category
import com.micontabilidad.app.resources.change_amount_help
import com.micontabilidad.app.resources.change_amount_title
import com.micontabilidad.app.resources.date
import com.micontabilidad.app.resources.delete
import com.micontabilidad.app.resources.edit_movement
import com.micontabilidad.app.resources.end_date
import com.micontabilidad.app.resources.error_amount
import com.micontabilidad.app.resources.error_category
import com.micontabilidad.app.resources.error_empty_title
import com.micontabilidad.app.resources.error_end_before_start
import com.micontabilidad.app.resources.error_not_found
import com.micontabilidad.app.resources.error_unexpected
import com.micontabilidad.app.resources.expense
import com.micontabilidad.app.resources.fixed
import com.micontabilidad.app.resources.from_date
import com.micontabilidad.app.resources.from_date_value
import com.micontabilidad.app.resources.has_end_date
import com.micontabilidad.app.resources.income
import com.micontabilidad.app.resources.initial_amount
import com.micontabilidad.app.resources.new_amount
import com.micontabilidad.app.resources.new_movement
import com.micontabilidad.app.resources.repeats_monthly
import com.micontabilidad.app.resources.save
import com.micontabilidad.app.resources.start_date
import com.micontabilidad.app.resources.title
import com.micontabilidad.app.resources.variable
import com.micontabilidad.app.ui.components.DateField
import com.micontabilidad.domain.model.MovementError
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun MovementEditorRoute(
    ledgerId: Long,
    movementId: Long?,
    initialDate: LocalDate?,
    onClose: () -> Unit,
    viewModel: MovementEditorViewModel = koinViewModel(
        key = "editor-$movementId-$initialDate",
        parameters = { parametersOf(ledgerId, movementId, initialDate) },
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isFinished) { if (state.isFinished) onClose() }
    MovementEditorScreen(
        state = state,
        actions = viewModel.toActions(),
        onBack = onClose,
    )
}

/** Acciones de la pantalla, agrupadas para no acoplar el composable al ViewModel. */
data class MovementEditorActions(
    val onTitleChange: (String) -> Unit,
    val onAmountChange: (String) -> Unit,
    val onTypeChange: (MovementType) -> Unit,
    val onNatureChange: (MovementNature) -> Unit,
    val onCategoryChange: (Long) -> Unit,
    val onDateChange: (LocalDate) -> Unit,
    val onFrequencyChange: (RecurrenceFrequency) -> Unit,
    val onIntervalChange: (String) -> Unit,
    val onEndDateChange: (LocalDate?) -> Unit,
    val onAmountChangeDateChange: (LocalDate) -> Unit,
    val onAmountChangeAmountChange: (String) -> Unit,
    val onApplyAmountChange: () -> Unit,
    val onStopFromChange: (LocalDate) -> Unit,
    val onStopRecurrence: () -> Unit,
    val onSave: () -> Unit,
    val onDelete: () -> Unit,
    val onErrorShown: () -> Unit,
)

private fun MovementEditorViewModel.toActions() = MovementEditorActions(
    onTitleChange = ::onTitleChange,
    onAmountChange = ::onAmountChange,
    onTypeChange = ::onTypeChange,
    onNatureChange = ::onNatureChange,
    onCategoryChange = ::onCategoryChange,
    onDateChange = ::onDateChange,
    onFrequencyChange = ::onFrequencyChange,
    onIntervalChange = ::onIntervalChange,
    onEndDateChange = ::onEndDateChange,
    onAmountChangeDateChange = ::onAmountChangeDateChange,
    onAmountChangeAmountChange = ::onAmountChangeAmountChange,
    onApplyAmountChange = ::onApplyAmountChange,
    onStopFromChange = ::onStopFromChange,
    onStopRecurrence = ::onStopRecurrence,
    onSave = ::onSave,
    onDelete = ::onDelete,
    onErrorShown = ::onErrorShown,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovementEditorScreen(state: MovementEditorUiState, actions: MovementEditorActions, onBack: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(getString(error.message()))
        actions.onErrorShown()
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (state.isNew) Res.string.new_movement else Res.string.edit_movement)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
                actions = {
                    if (!state.isNew) {
                        IconButton(onClick = actions.onDelete, enabled = !state.isSaving) {
                            Icon(Icons.Filled.Delete, stringResource(Res.string.delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MovementForm(state, actions)
            Button(
                onClick = actions.onSave,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.save)) }
            if (state.canChangeAmountFromDate) {
                AmountChangeSection(state, actions)
            }
            if (state.canStopRecurrence) {
                StopRecurrenceSection(state, actions)
            }
        }
    }
}

@Composable
private fun MovementForm(state: MovementEditorUiState, actions: MovementEditorActions) {
    SegmentedChoice(
        options = listOf(MovementType.EXPENSE to Res.string.expense, MovementType.INCOME to Res.string.income),
        selected = state.type,
        onSelect = actions.onTypeChange,
    )
    OutlinedTextField(
        value = state.title,
        onValueChange = actions.onTitleChange,
        label = { Text(stringResource(Res.string.title)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.amountText,
        onValueChange = actions.onAmountChange,
        label = {
            Text(stringResource(if (state.canChangeAmountFromDate) Res.string.initial_amount else Res.string.amount))
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
    CategoryDropdown(state, actions.onCategoryChange)
    SegmentedChoice(
        options = listOf(MovementNature.FIXED to Res.string.fixed, MovementNature.VARIABLE to Res.string.variable),
        selected = state.nature,
        onSelect = actions.onNatureChange,
    )
    DateField(
        label = stringResource(if (state.isRecurring) Res.string.start_date else Res.string.date),
        date = state.date,
        onDateChange = actions.onDateChange,
        modifier = Modifier.fillMaxWidth(),
    )
    FrequencyDropdown(state.frequency, actions.onFrequencyChange)
    if (state.needsInterval) {
        OutlinedTextField(
            value = state.intervalText,
            onValueChange = actions.onIntervalChange,
            label = {
                Text(
                    stringResource(
                        if (state.frequency == RecurrenceFrequency.EVERY_N_WEEKS) Res.string.interval_weeks else Res.string.interval_months,
                    ),
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (state.isRecurring) {
        LabeledSwitch(stringResource(Res.string.has_end_date), state.endDate != null) { enabled ->
            actions.onEndDateChange(if (enabled) state.date else null)
        }
        state.endDate?.let { endDate ->
            DateField(
                label = stringResource(Res.string.end_date),
                date = endDate,
                onDateChange = actions.onEndDateChange,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AmountChangeSection(state: MovementEditorUiState, actions: MovementEditorActions) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(Res.string.change_amount_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(Res.string.change_amount_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DateField(
                label = stringResource(Res.string.from_date),
                date = state.amountChange.from,
                onDateChange = actions.onAmountChangeDateChange,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = state.amountChange.amountText,
                onValueChange = actions.onAmountChangeAmountChange,
                label = { Text(stringResource(Res.string.new_amount)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = actions.onApplyAmountChange,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.apply_change)) }

            Text(stringResource(Res.string.amount_history), style = MaterialTheme.typography.labelLarge)
            state.amountHistory.forEach { change ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(Res.string.from_date_value, DateFormat.date(change.effectiveFrom)))
                    Text(MoneyFormat.display(change.amount))
                }
            }
        }
    }
}

@Composable
private fun StopRecurrenceSection(state: MovementEditorUiState, actions: MovementEditorActions) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(Res.string.stop_title), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(Res.string.stop_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DateField(
                label = stringResource(Res.string.stop_from),
                date = state.stopFrom,
                onDateChange = actions.onStopFromChange,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = actions.onStopRecurrence,
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.stop_action)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrequencyDropdown(selected: RecurrenceFrequency, onSelect: (RecurrenceFrequency) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = stringResource(selected.label()),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.repeats)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RecurrenceFrequency.entries.forEach { frequency ->
                DropdownMenuItem(
                    text = { Text(stringResource(frequency.label())) },
                    onClick = {
                        onSelect(frequency)
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun RecurrenceFrequency.label(): StringResource = when (this) {
    RecurrenceFrequency.NONE -> Res.string.freq_none
    RecurrenceFrequency.WEEKLY -> Res.string.freq_weekly
    RecurrenceFrequency.EVERY_N_WEEKS -> Res.string.freq_every_n_weeks
    RecurrenceFrequency.MONTHLY -> Res.string.freq_monthly
    RecurrenceFrequency.QUARTERLY -> Res.string.freq_quarterly
    RecurrenceFrequency.SEMIANNUAL -> Res.string.freq_semiannual
    RecurrenceFrequency.YEARLY -> Res.string.freq_yearly
    RecurrenceFrequency.EVERY_N_MONTHS -> Res.string.freq_every_n_months
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdown(state: MovementEditorUiState, onSelect: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = state.selectedCategory?.name.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(Res.string.category)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            state.categories.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.name) },
                    onClick = {
                        onSelect(category.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SegmentedChoice(options: List<Pair<T, StringResource>>, selected: T, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
            ) { Text(stringResource(label)) }
        }
    }
}

@Composable
private fun LabeledSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun EditorError.message(): StringResource = when (this) {
    EditorError.InvalidAmount -> Res.string.error_amount
    EditorError.InvalidInterval -> Res.string.error_interval
    EditorError.MissingCategory -> Res.string.error_category
    EditorError.Unexpected -> Res.string.error_unexpected
    is EditorError.Validation -> error.message()
}

/** Texto de un error de validación de movimientos; también lo usa el asistente al aplicar propuestas. */
internal fun MovementError.message(): StringResource = when (this) {
    MovementError.EMPTY_TITLE -> Res.string.error_empty_title
    MovementError.NON_POSITIVE_AMOUNT -> Res.string.error_amount
    MovementError.END_BEFORE_START -> Res.string.error_end_before_start
    MovementError.NOT_FOUND -> Res.string.error_not_found
    MovementError.NOT_RECURRING -> Res.string.error_not_recurring
    MovementError.CATEGORY_NOT_FOUND -> Res.string.error_category_not_found
}
