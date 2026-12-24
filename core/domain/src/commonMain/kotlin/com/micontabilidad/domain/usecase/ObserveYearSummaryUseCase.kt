package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.YearSummary
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.YearMonth

/** Resumen reactivo de un año completo, con diciembre del anterior para poder comparar enero. */
class ObserveYearSummaryUseCase(
    private val movementRepository: MovementRepository,
    private val categoryRepository: CategoryRepository,
) {
    operator fun invoke(ledgerId: Long, year: Int): Flow<YearSummary> =
        combine(
            movementRepository.observeMovementsBetween(ledgerId, YearMonth(year - 1, DECEMBER), YearMonth(year, DECEMBER)),
            categoryRepository.observeCategories(),
        ) { movements, categories ->
            val previousDecember = buildMonthSummary(YearMonth(year - 1, DECEMBER), movements, categories)
            val months = (1..DECEMBER).map { buildMonthSummary(YearMonth(year, it), movements, categories) }
            YearSummary(year, months, previousDecember)
        }

    private companion object {
        const val DECEMBER = 12
    }
}
