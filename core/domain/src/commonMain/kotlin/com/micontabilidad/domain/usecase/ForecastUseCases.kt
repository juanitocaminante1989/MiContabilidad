package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Forecast
import com.micontabilidad.domain.model.ForecastMonth
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.sum
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.repository.SettingsRepository
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.time.plusMonths
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

internal const val STARTING_BALANCE_KEY = "forecast_starting_balance_cents"

/** Saldo actual que el usuario indica como punto de partida de la previsión. */
class ObserveStartingBalanceUseCase(private val settings: SettingsRepository) {
    operator fun invoke(): Flow<Money> =
        settings.observe(STARTING_BALANCE_KEY).map { Money(it?.toLongOrNull() ?: 0L) }
}

class SetStartingBalanceUseCase(private val settings: SettingsRepository) {
    suspend operator fun invoke(balance: Money) = settings.put(STARTING_BALANCE_KEY, balance.cents.toString())
}

/**
 * Proyecta el saldo de los próximos [months] meses (el actual incluido). Del mes actual solo cuentan
 * los movimientos posteriores a hoy: se asume que el saldo inicial ya refleja lo ocurrido hasta hoy.
 */
class ObserveForecastUseCase(
    private val movementRepository: MovementRepository,
    private val settings: SettingsRepository,
    private val dateProvider: DateProvider,
) {
    operator fun invoke(months: Int = DEFAULT_MONTHS): Flow<Forecast> {
        val today = dateProvider.today()
        val first = today.yearMonth
        return combine(
            movementRepository.observeMovementsBetween(first, first.plusMonths(months - 1)),
            ObserveStartingBalanceUseCase(settings)(),
        ) { movements, startingBalance ->
            var balance = startingBalance
            val result = (0 until months).map { offset ->
                val month = first.plusMonths(offset)
                val income = movements.totalIn(month, MovementType.INCOME) { it > today }
                val expense = movements.totalIn(month, MovementType.EXPENSE) { it > today }
                balance = balance + income - expense
                ForecastMonth(month, income, expense, balance)
            }
            Forecast(startingBalance, result)
        }
    }

    private fun List<Movement>.totalIn(
        month: YearMonth,
        type: MovementType,
        dateFilter: (kotlinx.datetime.LocalDate) -> Boolean,
    ): Money = filter { it.type == type }
        .flatMap { movement -> movement.occurrenceDatesIn(month).filter(dateFilter).map { movement.amountAt(it) } }
        .sum()

    companion object {
        const val DEFAULT_MONTHS = 12
    }
}
