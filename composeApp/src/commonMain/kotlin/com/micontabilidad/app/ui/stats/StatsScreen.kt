package com.micontabilidad.app.ui.stats

import com.micontabilidad.app.ui.theme.LocalAppLanguage
import org.koin.core.parameter.parametersOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micontabilidad.app.presentation.format.DateFormat
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.app.presentation.stats.StatsUiState
import com.micontabilidad.app.presentation.stats.StatsViewModel
import com.micontabilidad.app.resources.*
import com.micontabilidad.app.ui.components.CategoryBreakdownChart
import com.micontabilidad.app.ui.theme.AppTheme
import com.micontabilidad.domain.model.Forecast
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MonthComparison
import com.micontabilidad.domain.model.YearSummary
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun StatsRoute(
    ledgerId: Long,
    onBack: () -> Unit,
    viewModel: StatsViewModel = koinViewModel(parameters = { parametersOf(ledgerId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(
        state = state,
        onBack = onBack,
        onPreviousYear = viewModel::onPreviousYear,
        onNextYear = viewModel::onNextYear,
        onStartingBalanceChange = viewModel::onStartingBalanceChange,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    state: StatsUiState,
    onBack: () -> Unit,
    onPreviousYear: () -> Unit,
    onNextYear: () -> Unit,
    onStartingBalanceChange: (String) -> Unit,
) {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.stats_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(Res.string.tab_year)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(Res.string.tab_forecast)) })
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (tab == 0) {
                    YearTab(state, onPreviousYear, onNextYear)
                } else {
                    ForecastTab(state, onStartingBalanceChange)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.YearTab(state: StatsUiState, onPreviousYear: () -> Unit, onNextYear: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = onPreviousYear) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(Res.string.previous_year))
        }
        Text(state.year.toString(), style = MaterialTheme.typography.titleLarge)
        IconButton(onClick = onNextYear) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(Res.string.next_year))
        }
    }
    val summary = state.summary
    if (summary == null) {
        CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        return
    }
    YearTotals(summary)
    MonthlyEvolution(summary)
    if (summary.averageExpenseByCategory.isNotEmpty()) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(Res.string.average_expense_by_category), style = MaterialTheme.typography.titleSmall)
                CategoryBreakdownChart(summary.averageExpenseByCategory, stringResource(Res.string.no_category))
            }
        }
    }
}

@Composable
private fun YearTotals(summary: YearSummary) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.year_totals), style = MaterialTheme.typography.titleSmall)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Total(stringResource(Res.string.income), summary.totalIncome, AppTheme.colors.income)
                Total(stringResource(Res.string.expense), summary.totalExpense, AppTheme.colors.expense)
                Total(stringResource(Res.string.balance), summary.balance, MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun Total(label: String, money: Money, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(MoneyFormat.display(money), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun MonthlyEvolution(summary: YearSummary) {
    val maxExpense = summary.months.maxOf { it.totalExpense.cents }.coerceAtLeast(1)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(Res.string.monthly_evolution), style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(Res.string.vs_previous),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            summary.months.forEachIndexed { index, month ->
                val change = summary.comparison(index)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(DateFormat.month(month.month, LocalAppLanguage.current).substringBefore(' '), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "+${MoneyFormat.display(month.totalIncome)}  -${MoneyFormat.display(month.totalExpense)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { month.totalExpense.cents.toFloat() / maxExpense },
                        color = AppTheme.colors.expense,
                        trackColor = AppTheme.colors.chartTrack,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    change?.let { ChangeText(it) }
                }
            }
        }
    }
}

@Composable
private fun ChangeText(change: MonthComparison) {
    // Un gasto que sube es malo (rojo); un gasto que baja es bueno (verde).
    val expenseColor = when {
        change.expenseChange.cents > 0 -> AppTheme.colors.expense
        change.expenseChange.cents < 0 -> AppTheme.colors.income
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "${stringResource(Res.string.expense)} ${signed(change.expenseChange)}",
            style = MaterialTheme.typography.labelSmall,
            color = expenseColor,
        )
        Text(
            "${stringResource(Res.string.income)} ${signed(change.incomeChange)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun signed(money: Money) = (if (money.cents > 0) "+" else "") + MoneyFormat.display(money)

@Composable
private fun ColumnScope.ForecastTab(state: StatsUiState, onStartingBalanceChange: (String) -> Unit) {
    val forecast = state.forecast
    Text(
        stringResource(Res.string.forecast_help),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (forecast == null) {
        CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        return
    }
    // Lo escrito se conserva localmente: el valor guardado solo se usa al abrir la pantalla.
    var typed by remember { mutableStateOf<String?>(null) }
    OutlinedTextField(
        value = typed ?: MoneyFormat.toInput(forecast.startingBalance),
        onValueChange = {
            typed = it
            onStartingBalanceChange(it)
        },
        label = { Text(stringResource(Res.string.current_balance)) },
        isError = state.balanceError,
        supportingText = if (state.balanceError) ({ Text(stringResource(Res.string.error_balance)) }) else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(),
    )
    ForecastTable(forecast)
}

@Composable
private fun ForecastTable(forecast: Forecast) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.end_balance), style = MaterialTheme.typography.titleSmall)
            forecast.months.forEachIndexed { index, month ->
                if (index > 0) HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text(DateFormat.month(month.month, LocalAppLanguage.current), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            signed(month.net),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (month.net.cents < 0) AppTheme.colors.expense else AppTheme.colors.income,
                        )
                    }
                    Text(
                        MoneyFormat.display(month.endBalance),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (month.endBalance.cents < 0) AppTheme.colors.expense else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
