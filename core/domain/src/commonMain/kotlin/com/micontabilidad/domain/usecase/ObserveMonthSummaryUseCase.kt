package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.MonthSummary
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementOccurrence
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.YearMonth

/** Calcula, de forma reactiva, el desglose de un mes a partir de los movimientos guardados. */
class ObserveMonthSummaryUseCase(
    private val movementRepository: MovementRepository,
    private val categoryRepository: CategoryRepository,
) {
    operator fun invoke(month: YearMonth): Flow<MonthSummary> =
        combine(
            movementRepository.observeMovementsIn(month),
            categoryRepository.observeCategories(),
        ) { movements, categories -> buildSummary(month, movements, categories) }

    internal fun buildSummary(
        month: YearMonth,
        movements: List<Movement>,
        categories: List<Category>,
    ): MonthSummary {
        val categoriesById = categories.associateBy { it.id }
        val occurrences = movements.mapNotNull { movement ->
            val date = movement.occurrenceDateIn(month) ?: return@mapNotNull null
            MovementOccurrence(
                movementId = movement.id,
                title = movement.title,
                type = movement.type,
                nature = movement.nature,
                category = categoriesById[movement.categoryId],
                date = date,
                amount = movement.amountAt(date),
                isRecurring = movement.isRecurring,
            )
        }.sortedWith(compareBy({ it.date }, { it.title }))
        return MonthSummary(month, occurrences)
    }
}
