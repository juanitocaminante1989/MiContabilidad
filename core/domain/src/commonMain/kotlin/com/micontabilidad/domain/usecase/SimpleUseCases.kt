package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.Flow

class GetMovementUseCase(private val repository: MovementRepository) {
    /** `null` si no existe o es de otra contabilidad. */
    suspend operator fun invoke(ledgerId: Long, id: Long): Movement? =
        repository.getMovement(id)?.takeIf { it.ledgerId == ledgerId }
}

class DeleteMovementUseCase(private val repository: MovementRepository) {
    suspend operator fun invoke(id: Long) = repository.delete(id)
}

class ObserveCategoriesUseCase(private val repository: CategoryRepository) {
    operator fun invoke(): Flow<List<Category>> = repository.observeCategories()
}
