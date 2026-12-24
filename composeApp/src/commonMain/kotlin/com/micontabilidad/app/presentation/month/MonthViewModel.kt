package com.micontabilidad.app.presentation.month

import com.micontabilidad.domain.usecase.ObserveLedgersUseCase
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.MovementFilter
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.ObserveRemindersUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth

/** Estado de la pantalla principal: desglose del mes seleccionado, filtros y avisos. */
class MonthViewModel(
    private val ledgerId: Long,
    private val observeMonthSummary: ObserveMonthSummaryUseCase,
    observeCategories: ObserveCategoriesUseCase,
    observeReminders: ObserveRemindersUseCase,
    private val dateProvider: DateProvider,
    observeLedgers: ObserveLedgersUseCase,
) : ViewModel() {

    private val currentMonth: YearMonth get() = dateProvider.today().yearMonth
    private val selectedMonth = MutableStateFlow(currentMonth)
    private val filter = MutableStateFlow(MovementFilter())

    /** El mes seleccionado junto con su resumen, o `null` mientras se calcula. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthSummaries = selectedMonth.flatMapLatest { month ->
        observeMonthSummary(ledgerId, month)
            .map<MonthSummary, MonthSummary?> { it }
            .onStart { emit(null) }
            .map { summary -> month to summary }
    }

    val uiState: StateFlow<MonthUiState> = combine(
        monthSummaries,
        filter,
        observeCategories(),
        observeReminders(ledgerId),
        observeLedgers(),
    ) { (month, summary), filter, categories, reminders, ledgers ->
        val ledger = ledgers.firstOrNull { it.id == ledgerId }
        MonthUiState(
            month = month,
            isCurrentMonth = month == currentMonth,
            summary = summary?.filtered(filter),
            filter = filter,
            categories = categories,
            reminders = reminders,
            ledgerName = ledger?.name.orEmpty(),
            isLedgerMissing = ledger == null,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = MonthUiState(selectedMonth.value, isCurrentMonth = true),
    )

    fun onPreviousMonth() = selectedMonth.update { it.minusMonth() }

    fun onNextMonth() = selectedMonth.update { it.plusMonth() }

    fun onCurrentMonth() {
        selectedMonth.value = currentMonth
    }

    fun onQueryChange(query: String) = filter.update { it.copy(query = query) }

    fun onTypeFilterChange(type: MovementType?) = filter.update { it.copy(type = type) }

    fun onNatureFilterChange(nature: MovementNature?) = filter.update { it.copy(nature = nature) }

    fun onCategoryFilterChange(categoryId: Long?) = filter.update { it.copy(categoryId = categoryId) }

    fun onClearFilters() {
        filter.value = MovementFilter()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
