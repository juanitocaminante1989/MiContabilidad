package com.micontabilidad.app.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.micontabilidad.app.presentation.format.MoneyFormat
import com.micontabilidad.domain.model.Forecast
import com.micontabilidad.domain.model.YearSummary
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ObserveForecastUseCase
import com.micontabilidad.domain.usecase.ObserveYearSummaryUseCase
import com.micontabilidad.domain.usecase.SetStartingBalanceUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StatsUiState(
    val year: Int,
    val summary: YearSummary? = null,
    val forecast: Forecast? = null,
    val balanceError: Boolean = false,
)

/** Resumen anual con comparativas y previsión de saldo. */
class StatsViewModel(
    private val ledgerId: Long,
    dateProvider: DateProvider,
    private val observeYearSummary: ObserveYearSummaryUseCase,
    observeForecast: ObserveForecastUseCase,
    private val setStartingBalance: SetStartingBalanceUseCase,
) : ViewModel() {

    private val year = MutableStateFlow(dateProvider.today().year)
    private val balanceError = MutableStateFlow(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<StatsUiState> = combine(
        year,
        year.flatMapLatest { observeYearSummary(ledgerId, it) },
        observeForecast(ledgerId),
        balanceError,
    ) { year, summary, forecast, balanceError ->
        // Al cambiar de año, el resumen anterior puede llegar un instante tarde: se descarta si no coincide.
        StatsUiState(year, summary.takeIf { it.year == year }, forecast, balanceError)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StatsUiState(year.value))

    fun onPreviousYear() = year.update { it - 1 }

    fun onNextYear() = year.update { it + 1 }

    /** Guarda el saldo actual (admite negativo, p. ej. "-120,50") que sirve de punto de partida. */
    fun onStartingBalanceChange(text: String) {
        val balance = MoneyFormat.parseSigned(text)
        balanceError.value = balance == null
        balance ?: return
        viewModelScope.launch { setStartingBalance(ledgerId, balance) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
