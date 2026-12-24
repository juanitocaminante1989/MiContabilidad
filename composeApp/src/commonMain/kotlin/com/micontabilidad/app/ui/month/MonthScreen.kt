package com.micontabilidad.app.ui.month

import org.koin.core.parameter.parametersOf
import com.micontabilidad.app.ui.theme.LocalAppLanguage
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.presentation.format.DateFormat
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.app.presentation.month.MonthUiState
import com.micontabilidad.app.presentation.month.MonthViewModel
import com.micontabilidad.app.resources.*
import com.micontabilidad.app.ui.components.CategoryBreakdownChart
import com.micontabilidad.app.ui.theme.AppTheme
import com.micontabilidad.domain.model.BudgetProgress
import com.micontabilidad.domain.model.BudgetState
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.MovementFilter
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementOccurrence
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Reminders
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Conecta la pantalla con su ViewModel; la pantalla en sí no conoce Koin ni el ViewModel. */
@Composable
fun MonthRoute(
    ledgerId: Long,
    onBack: () -> Unit,
    onAddMovement: (initialDate: LocalDate?) -> Unit,
    onOpenMovement: (Long) -> Unit,
    onOpenCategories: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenTransfer: () -> Unit,
    onOpenAssistant: () -> Unit,
    viewModel: MonthViewModel = koinViewModel(parameters = { parametersOf(ledgerId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.isLedgerMissing) { if (state.isLedgerMissing) onBack() }
    MonthScreen(
        state = state,
        actions = MonthActions(
            onBack = onBack,
            onPreviousMonth = viewModel::onPreviousMonth,
            onNextMonth = viewModel::onNextMonth,
            onCurrentMonth = viewModel::onCurrentMonth,
            // En el mes actual se propone hoy (null); en otro mes, su primer día.
            onAddMovement = { onAddMovement(if (state.isCurrentMonth) null else state.month.firstDay) },
            onOpenMovement = onOpenMovement,
            onQueryChange = viewModel::onQueryChange,
            onTypeFilterChange = viewModel::onTypeFilterChange,
            onNatureFilterChange = viewModel::onNatureFilterChange,
            onCategoryFilterChange = viewModel::onCategoryFilterChange,
            onClearFilters = viewModel::onClearFilters,
            onOpenCategories = onOpenCategories,
            onOpenStats = onOpenStats,
            onOpenTransfer = onOpenTransfer,
            onOpenAssistant = onOpenAssistant,
        ),
    )
}

/** Acciones de la pantalla principal, agrupadas para no acoplar el composable al ViewModel. */
data class MonthActions(
    val onBack: () -> Unit,
    val onPreviousMonth: () -> Unit,
    val onNextMonth: () -> Unit,
    val onCurrentMonth: () -> Unit,
    val onAddMovement: () -> Unit,
    val onOpenMovement: (Long) -> Unit,
    val onQueryChange: (String) -> Unit,
    val onTypeFilterChange: (MovementType?) -> Unit,
    val onNatureFilterChange: (MovementNature?) -> Unit,
    val onCategoryFilterChange: (Long?) -> Unit,
    val onClearFilters: () -> Unit,
    val onOpenCategories: () -> Unit,
    val onOpenStats: () -> Unit,
    val onOpenTransfer: () -> Unit,
    val onOpenAssistant: () -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthScreen(state: MonthUiState, actions: MonthActions) {
    var showFilters by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.ledgerName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { showFilters = !showFilters }) {
                        Icon(Icons.Filled.Search, stringResource(Res.string.search))
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, stringResource(Res.string.more_options))
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            MenuEntry(Res.string.menu_assistant) { showMenu = false; actions.onOpenAssistant() }
                            MenuEntry(Res.string.menu_categories) { showMenu = false; actions.onOpenCategories() }
                            MenuEntry(Res.string.menu_stats) { showMenu = false; actions.onOpenStats() }
                            MenuEntry(Res.string.menu_transfer) { showMenu = false; actions.onOpenTransfer() }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = actions.onAddMovement) {
                Icon(Icons.Filled.Add, stringResource(Res.string.add_movement))
            }
        },
    ) { padding ->
        val summary = state.summary
        if (summary == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
                MonthSelector(state, actions)
                MonthContent(
                    state = state,
                    summary = summary,
                    showFilters = showFilters || state.filter.isActive,
                    actions = actions,
                    contentPadding = PaddingValues(bottom = 88.dp),
                )
            }
        }
    }
}

@Composable
private fun MonthSelector(state: MonthUiState, actions: MonthActions) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = actions.onPreviousMonth) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(Res.string.previous_month))
        }
        Text(
            DateFormat.month(state.month, LocalAppLanguage.current),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        if (!state.isCurrentMonth) {
            TextButton(onClick = actions.onCurrentMonth) { Text(stringResource(Res.string.current_month)) }
        }
        IconButton(onClick = actions.onNextMonth) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(Res.string.next_month))
        }
    }
}

@Composable
private fun MenuEntry(label: org.jetbrains.compose.resources.StringResource, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(stringResource(label)) }, onClick = onClick)
}

@Composable
private fun MonthContent(
    state: MonthUiState,
    summary: MonthSummary,
    showFilters: Boolean,
    actions: MonthActions,
    contentPadding: PaddingValues,
) {
    val noCategory = stringResource(Res.string.no_category)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TotalsCard(summary, Modifier.padding(horizontal = 16.dp)) }
        state.reminders?.takeUnless { it.isEmpty }?.let { reminders ->
            item { RemindersCard(reminders, Modifier.padding(horizontal = 16.dp)) }
        }
        if (summary.budgets.isNotEmpty()) {
            item { BudgetsCard(summary.budgets, Modifier.padding(horizontal = 16.dp)) }
        }
        if (showFilters) {
            item { FilterBar(state.filter, state.categories, actions, Modifier.padding(horizontal = 16.dp)) }
        }
        if (summary.occurrences.isEmpty()) {
            item {
                Text(
                    text = stringResource(if (state.filter.isActive) Res.string.no_results else Res.string.empty_month),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(24.dp),
                )
            }
            return@LazyColumn
        }
        if (summary.expensesByCategory.isNotEmpty()) {
            item {
                ChartCard(stringResource(Res.string.expenses_by_category)) {
                    CategoryBreakdownChart(summary.expensesByCategory, noCategory)
                }
            }
        }
        if (summary.incomesByCategory.isNotEmpty()) {
            item {
                ChartCard(stringResource(Res.string.incomes_by_category)) {
                    CategoryBreakdownChart(summary.incomesByCategory, noCategory)
                }
            }
        }
        item {
            Text(
                text = stringResource(Res.string.movements),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        // Un movimiento semanal aparece varias veces en el mes: la clave incluye la fecha.
        items(summary.occurrences, key = { "${it.movementId}-${it.date}" }) { occurrence ->
            OccurrenceItem(occurrence, noCategory, onClick = { actions.onOpenMovement(occurrence.movementId) })
            HorizontalDivider(Modifier.padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun TotalsCard(summary: MonthSummary, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TotalColumn(stringResource(Res.string.income), MoneyFormat.display(summary.totalIncome), AppTheme.colors.income)
            TotalColumn(stringResource(Res.string.expense), MoneyFormat.display(summary.totalExpense), AppTheme.colors.expense)
            TotalColumn(stringResource(Res.string.balance), MoneyFormat.display(summary.balance), MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun TotalColumn(label: String, value: String, valueColor: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
    }
}

@Composable
private fun RemindersCard(reminders: Reminders, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(Res.string.reminders_title), style = MaterialTheme.typography.titleSmall)
            if (reminders.upcomingPayments.isNotEmpty()) {
                Text(
                    stringResource(Res.string.upcoming_payments),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                reminders.upcomingPayments.forEach { payment ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${DateFormat.date(payment.date)} · ${payment.title}", Modifier.weight(1f))
                        Text(MoneyFormat.display(payment.amount), color = AppTheme.colors.expense)
                    }
                }
            }
            reminders.budgetAlerts.forEach { alert -> BudgetRow(alert) }
        }
    }
}

@Composable
private fun BudgetsCard(budgets: List<BudgetProgress>, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(Res.string.budgets_title), style = MaterialTheme.typography.titleSmall)
            budgets.forEach { BudgetRow(it) }
        }
    }
}

@Composable
private fun BudgetRow(progress: BudgetProgress) {
    val color = when (progress.state) {
        BudgetState.EXCEEDED -> AppTheme.colors.expense
        BudgetState.NEAR -> MaterialTheme.colorScheme.tertiary
        BudgetState.OK -> MaterialTheme.colorScheme.primary
    }
    val status = when (progress.state) {
        BudgetState.EXCEEDED -> stringResource(Res.string.budget_exceeded)
        BudgetState.NEAR -> stringResource(Res.string.budget_near)
        BudgetState.OK -> null
    }
    val amounts = stringResource(
        Res.string.budget_progress,
        MoneyFormat.display(progress.spent),
        MoneyFormat.display(progress.limit),
    )
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(progress.category.name, style = MaterialTheme.typography.bodyMedium)
            Text(
                "$amounts · ${progress.percent} %",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { (progress.percent / PERCENT_FULL).coerceIn(0f, 1f) },
            color = color,
            modifier = Modifier.fillMaxWidth(),
        )
        status?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = color) }
    }
}

private const val PERCENT_FULL = 100f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterBar(
    filter: MovementFilter,
    categories: List<Category>,
    actions: MonthActions,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = filter.query,
            onValueChange = actions.onQueryChange,
            placeholder = { Text(stringResource(Res.string.search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = {
                if (filter.query.isNotEmpty()) {
                    IconButton(onClick = { actions.onQueryChange("") }) {
                        Icon(Icons.Filled.Close, stringResource(Res.string.clear_search))
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleChip(Res.string.expenses_filter, filter.type == MovementType.EXPENSE) {
                actions.onTypeFilterChange(if (it) MovementType.EXPENSE else null)
            }
            ToggleChip(Res.string.incomes_filter, filter.type == MovementType.INCOME) {
                actions.onTypeFilterChange(if (it) MovementType.INCOME else null)
            }
            ToggleChip(Res.string.fixed_plural, filter.nature == MovementNature.FIXED) {
                actions.onNatureFilterChange(if (it) MovementNature.FIXED else null)
            }
            ToggleChip(Res.string.variable_plural, filter.nature == MovementNature.VARIABLE) {
                actions.onNatureFilterChange(if (it) MovementNature.VARIABLE else null)
            }
            CategoryFilterChip(filter.categoryId, categories, actions.onCategoryFilterChange)
        }
        if (filter.isActive) {
            TextButton(onClick = actions.onClearFilters) { Text(stringResource(Res.string.clear_filters)) }
        }
    }
}

@Composable
private fun ToggleChip(label: org.jetbrains.compose.resources.StringResource, selected: Boolean, onToggle: (Boolean) -> Unit) {
    FilterChip(selected = selected, onClick = { onToggle(!selected) }, label = { Text(stringResource(label)) })
}

@Composable
private fun CategoryFilterChip(selectedId: Long?, categories: List<Category>, onSelect: (Long?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val allLabel = stringResource(Res.string.all_categories)
    Box {
        FilterChip(
            selected = selectedId != null,
            onClick = { expanded = true },
            label = { Text(categories.firstOrNull { it.id == selectedId }?.name ?: stringResource(Res.string.category)) },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text(allLabel) }, onClick = { onSelect(null); expanded = false })
            categories.forEach { category ->
                DropdownMenuItem(text = { Text(category.name) }, onClick = { onSelect(category.id); expanded = false })
            }
        }
    }
}

@Composable
private fun ChartCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            content()
        }
    }
}

@Composable
private fun OccurrenceItem(occurrence: MovementOccurrence, noCategory: String, onClick: () -> Unit) {
    val isIncome = occurrence.type == MovementType.INCOME
    val nature = stringResource(
        if (occurrence.nature == MovementNature.FIXED) Res.string.fixed else Res.string.variable,
    )
    val details = buildList {
        add(occurrence.category?.name ?: noCategory)
        add(DateFormat.date(occurrence.date))
        add(nature)
        if (occurrence.isRecurring) add(stringResource(Res.string.recurring))
    }.joinToString(" · ")
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        headlineContent = { Text(occurrence.title) },
        supportingContent = { Text(details) },
        trailingContent = {
            Text(
                text = (if (isIncome) "+" else "-") + MoneyFormat.display(occurrence.amount),
                color = if (isIncome) AppTheme.colors.income else AppTheme.colors.expense,
                style = MaterialTheme.typography.titleSmall,
            )
        },
    )
}
