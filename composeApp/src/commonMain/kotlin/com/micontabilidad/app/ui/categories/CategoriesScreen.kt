package com.micontabilidad.app.ui.categories

import org.koin.core.parameter.parametersOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.presentation.categories.CategoriesError
import com.micontabilidad.app.presentation.categories.CategoriesUiState
import com.micontabilidad.app.presentation.categories.CategoriesViewModel
import com.micontabilidad.app.presentation.categories.CategoryItem
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.app.resources.*
import com.micontabilidad.domain.model.CategoryError
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Colores que se pueden asignar a una categoría (ARGB). */
private val Palette = listOf(
    0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00ACC1, 0xFF1E88E5, 0xFF5E35B1, 0xFFD81B60, 0xFF6D4C41,
)

@Composable
fun CategoriesRoute(
    ledgerId: Long,
    onBack: () -> Unit,
    viewModel: CategoriesViewModel = koinViewModel(parameters = { parametersOf(ledgerId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CategoriesScreen(
        state = state,
        onBack = onBack,
        onAdd = viewModel::onAdd,
        onUpdate = { id, name, color, budget ->
            viewModel.onUpdate(id, name, color)
            viewModel.onBudgetChange(id, budget)
        },
        onDelete = viewModel::onDelete,
        onErrorShown = viewModel::onErrorShown,
    )
}

private sealed interface Dialog {
    data object Add : Dialog
    data class Edit(val item: CategoryItem) : Dialog
    data class Delete(val item: CategoryItem) : Dialog
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    state: CategoriesUiState,
    onBack: () -> Unit,
    onAdd: (name: String, color: Long?) -> Unit,
    onUpdate: (id: Long, name: String, color: Long?, budget: String) -> Unit,
    onDelete: (id: Long, reassignTo: Long) -> Unit,
    onErrorShown: () -> Unit,
) {
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        val error = state.error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(getString(error.message()))
        onErrorShown()
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.categories_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { dialog = Dialog.Add }) {
                Icon(Icons.Filled.Add, stringResource(Res.string.add_category))
            }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding)) {
            items(state.items, key = { it.category.id }) { item ->
                CategoryRow(
                    item,
                    onEdit = { dialog = Dialog.Edit(item) },
                    onDelete = { dialog = Dialog.Delete(item) },
                )
                HorizontalDivider()
            }
            item { Box(Modifier.size(88.dp)) }
        }
    }
    when (val current = dialog) {
        Dialog.Add -> CategoryDialog(
            item = null,
            onDismiss = { dialog = null },
            onConfirm = { name, color, _ ->
                onAdd(name, color)
                dialog = null
            },
        )
        is Dialog.Edit -> CategoryDialog(
            item = current.item,
            onDismiss = { dialog = null },
            onConfirm = { name, color, budget ->
                onUpdate(current.item.category.id, name, color, budget)
                dialog = null
            },
        )
        is Dialog.Delete -> DeleteDialog(
            item = current.item,
            others = state.items.filter { it.category.id != current.item.category.id },
            onDismiss = { dialog = null },
            onConfirm = { replacement ->
                onDelete(current.item.category.id, replacement)
                dialog = null
            },
        )
        null -> Unit
    }
}

@Composable
private fun CategoryRow(item: CategoryItem, onEdit: () -> Unit, onDelete: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onEdit),
        leadingContent = { ColorDot(item.category.color) },
        headlineContent = { Text(item.category.name) },
        supportingContent = {
            Text(
                item.budget?.let { stringResource(Res.string.budget_limit_value, MoneyFormat.display(it)) }
                    ?: stringResource(Res.string.budget_none),
            )
        },
        trailingContent = {
            Row {
                IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, stringResource(Res.string.edit)) }
                IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, stringResource(Res.string.delete_category)) }
            }
        },
    )
}

@Composable
private fun ColorDot(color: Long?, modifier: Modifier = Modifier) {
    val fill = color?.let { Color(it.toInt()) }
    Box(
        modifier
            .size(20.dp)
            .background(fill ?: Color.Transparent, CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

@Composable
private fun CategoryDialog(
    item: CategoryItem?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, color: Long?, budget: String) -> Unit,
) {
    var name by remember { mutableStateOf(item?.category?.name.orEmpty()) }
    var color by remember { mutableStateOf(item?.category?.color) }
    var budget by remember { mutableStateOf(item?.budget?.let(MoneyFormat::toInput).orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (item == null) Res.string.add_category else Res.string.edit_category)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.category_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(Res.string.category_color), style = MaterialTheme.typography.labelLarge)
                ColorPicker(color) { color = it }
                if (item != null) {
                    OutlinedTextField(
                        value = budget,
                        onValueChange = { budget = it },
                        label = { Text(stringResource(Res.string.budget_monthly)) },
                        supportingText = { Text(stringResource(Res.string.budget_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name, color, budget) }) { Text(stringResource(Res.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun ColorPicker(selected: Long?, onSelect: (Long?) -> Unit) {
    val noColor = stringResource(Res.string.no_color)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        (listOf<Long?>(null) + Palette).forEach { option ->
            val isSelected = option == selected
            Box(
                Modifier
                    .size(if (isSelected) 32.dp else 26.dp)
                    .clickable { onSelect(option) }
                    .semantics { contentDescription = if (option == null) noColor else "#${option.toString(16).takeLast(6)}" },
                contentAlignment = Alignment.Center,
            ) {
                ColorDot(option, Modifier.size(if (isSelected) 28.dp else 22.dp).let {
                    if (isSelected) it.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else it
                })
            }
        }
    }
}

@Composable
private fun DeleteDialog(
    item: CategoryItem,
    others: List<CategoryItem>,
    onDismiss: () -> Unit,
    onConfirm: (replacement: Long) -> Unit,
) {
    var replacement by remember { mutableStateOf(others.firstOrNull()?.category?.id) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.delete_category)) },
        text = {
            Column {
                Text("${item.category.name}. ${stringResource(Res.string.delete_category_help)}")
                Text(
                    stringResource(Res.string.move_to),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(top = 12.dp),
                )
                others.forEach { other ->
                    Row(
                        Modifier.fillMaxWidth().clickable { replacement = other.category.id },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = replacement == other.category.id, onClick = { replacement = other.category.id })
                        Text(other.category.name)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { replacement?.let(onConfirm) }, enabled = replacement != null) {
                Text(stringResource(Res.string.delete))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

private fun CategoriesError.message(): StringResource = when (this) {
    CategoriesError.InvalidAmount -> Res.string.error_amount
    CategoriesError.Unexpected -> Res.string.error_unexpected
    is CategoriesError.Validation -> when (error) {
        CategoryError.EMPTY_NAME -> Res.string.error_category_empty
        CategoryError.DUPLICATE_NAME -> Res.string.error_category_duplicate
        CategoryError.NOT_FOUND -> Res.string.error_category_not_found
        CategoryError.INVALID_REPLACEMENT -> Res.string.error_category_replacement
    }
}
