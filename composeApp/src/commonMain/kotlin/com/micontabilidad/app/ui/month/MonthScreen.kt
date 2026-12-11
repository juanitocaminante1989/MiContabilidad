package com.micontabilidad.app.ui.month

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.presentation.format.DateFormat
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.app.presentation.month.MonthUiState
import com.micontabilidad.app.presentation.month.MonthViewModel
import com.micontabilidad.app.resources.Res
import com.micontabilidad.app.resources.add_movement
import com.micontabilidad.app.resources.balance
import com.micontabilidad.app.resources.current_month
import com.micontabilidad.app.resources.empty_month
import com.micontabilidad.app.resources.expense
import com.micontabilidad.app.resources.expenses_by_category
import com.micontabilidad.app.resources.fixed
import com.micontabilidad.app.resources.income
import com.micontabilidad.app.resources.incomes_by_category
import com.micontabilidad.app.resources.monthly
import com.micontabilidad.app.resources.movements
import com.micontabilidad.app.resources.next_month
import com.micontabilidad.app.resources.no_category
import com.micontabilidad.app.resources.previous_month
import com.micontabilidad.app.resources.variable
import com.micontabilidad.app.ui.components.CategoryBreakdownChart
import com.micontabilidad.app.ui.theme.AppTheme
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementOccurrence
import com.micontabilidad.domain.model.MovementType
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Conecta la pantalla con su ViewModel; la pantalla en sí no conoce Koin ni el ViewModel. */
@Composable
fun MonthRoute(
    onAddMovement: (initialDate: LocalDate?) -> Unit,
    onOpenMovement: (Long) -> Unit,
    viewModel: MonthViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MonthScreen(
        state = state,
        onPreviousMonth = viewModel::onPreviousMonth,
        onNextMonth = viewModel::onNextMonth,
        onCurrentMonth = viewModel::onCurrentMonth,
        // En el mes actual se propone hoy (null); en otro mes, su primer día.
        onAddMovement = { onAddMovement(if (state.isCurrentMonth) null else state.month.firstDay) },
        onOpenMovement = onOpenMovement,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthScreen(
    state: MonthUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCurrentMonth: () -> Unit,
    onAddMovement: () -> Unit,
    onOpenMovement: (Long) -> Unit,
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(DateFormat.month(state.month)) },
                navigationIcon = {
                    IconButton(onClick = onPreviousMonth) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(Res.string.previous_month))
                    }
                },
                actions = {
                    if (!state.isCurrentMonth) {
                        TextButton(onClick = onCurrentMonth) { Text(stringResource(Res.string.current_month)) }
                    }
                    IconButton(onClick = onNextMonth) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(Res.string.next_month))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddMovement) {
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
            MonthContent(summary, onOpenMovement, PaddingValues(top = padding.calculateTopPadding(), bottom = 88.dp))
        }
    }
}

@Composable
private fun MonthContent(summary: MonthSummary, onOpenMovement: (Long) -> Unit, contentPadding: PaddingValues) {
    val noCategory = stringResource(Res.string.no_category)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TotalsCard(summary, Modifier.padding(horizontal = 16.dp)) }
        if (summary.occurrences.isEmpty()) {
            item {
                Text(
                    text = stringResource(Res.string.empty_month),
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
        items(summary.occurrences, key = { it.movementId }) { occurrence ->
            OccurrenceItem(occurrence, noCategory, onClick = { onOpenMovement(occurrence.movementId) })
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
private fun TotalColumn(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = valueColor)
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
        if (occurrence.isRecurring) add(stringResource(Res.string.monthly))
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
