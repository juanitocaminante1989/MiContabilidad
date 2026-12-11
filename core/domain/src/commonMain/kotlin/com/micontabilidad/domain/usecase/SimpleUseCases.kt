package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.Flow

class GetMovementUseCase(private val repository: MovementRepository) {
    suspend operator fun invoke(id: Long): Movement? = repository.getMovement(id)
}

class DeleteMovementUseCase(private val repository: MovementRepository) {
    suspend operator fun invoke(id: Long) = repository.delete(id)
}

class ObserveCategoriesUseCase(private val repository: CategoryRepository) {
    operator fun invoke(): Flow<List<Category>> = repository.observeCategories()
}

class AddCategoryUseCase(private val repository: CategoryRepository) {
    suspend operator fun invoke(name: String): Result<Long> = runCatching {
        require(name.isNotBlank()) { "El nombre de la categoría no puede estar vacío" }
        repository.add(name.trim())
    }
}
