package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Forecast
import com.micontabilidad.domain.model.ForecastMonth
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.sum
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.repository.LedgerRepository
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.time.plusMonths
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth

/** Saldo actual que el usuario indica como punto de partida de la previsión. */
class SetStartingBalanceUseCase(private val ledgers: LedgerRepository) {
    suspend operator fun invoke(ledgerId: Long, balance: Money) = ledgers.setStartingBalance(ledgerId, balance)
}

/**
 * Proyecta el saldo de los próximos [months] meses (el actual incluido). Del mes actual solo cuentan
 * los movimientos posteriores a hoy: se asume que el saldo inicial ya refleja lo ocurrido hasta hoy.
 */
class ObserveForecastUseCase(
    private val movementRepository: MovementRepository,
    private val ledgers: LedgerRepository,
    private val dateProvider: DateProvider,
) {
    operator fun invoke(ledgerId: Long, months: Int = DEFAULT_MONTHS): Flow<Forecast> {
        val today = dateProvider.today()
        val first = today.yearMonth
        return combine(
            movementRepository.observeMovementsBetween(ledgerId, first, first.plusMonths(months - 1)),
            ledgers.observeStartingBalance(ledgerId),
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
