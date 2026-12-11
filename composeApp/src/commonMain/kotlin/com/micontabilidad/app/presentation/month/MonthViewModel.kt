package com.micontabilidad.app.presentation.month

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minusMonth
import kotlinx.datetime.plusMonth
import kotlinx.datetime.yearMonth

/** Estado de la pantalla principal: desglose del mes seleccionado. */
class MonthViewModel(
    private val observeMonthSummary: ObserveMonthSummaryUseCase,
    private val dateProvider: DateProvider,
) : ViewModel() {

    private val currentMonth: YearMonth get() = dateProvider.today().yearMonth
    private val selectedMonth = MutableStateFlow(currentMonth)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<MonthUiState> = selectedMonth
        .flatMapLatest { month ->
            observeMonthSummary(month)
                .map { summary -> MonthUiState(month, month == currentMonth, summary) }
                .onStart { emit(MonthUiState(month, month == currentMonth)) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = MonthUiState(selectedMonth.value, isCurrentMonth = true),
        )

    fun onPreviousMonth() = selectedMonth.update { it.minusMonth() }

    fun onNextMonth() = selectedMonth.update { it.plusMonth() }

    fun onCurrentMonth() {
        selectedMonth.value = currentMonth
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
