package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.CategoryError
import com.micontabilidad.domain.model.CategoryValidationException
import com.micontabilidad.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.first

class AddCategoryUseCase(private val repository: CategoryRepository) {
    suspend operator fun invoke(name: String, color: Long? = null): Result<Long> = runCatching {
        val clean = validName(repository, name, ignoreId = null)
        repository.add(clean, color)
    }
}

class UpdateCategoryUseCase(private val repository: CategoryRepository) {
    suspend operator fun invoke(id: Long, name: String, color: Long?): Result<Unit> = runCatching {
        if (repository.observeCategories().first().none { it.id == id }) {
            throw CategoryValidationException(CategoryError.NOT_FOUND)
        }
        repository.update(id, validName(repository, name, ignoreId = id), color)
    }
}

/** Borra una categoría reasignando sus movimientos a [reassignTo], que debe existir y ser distinta. */
class DeleteCategoryUseCase(private val repository: CategoryRepository) {
    suspend operator fun invoke(id: Long, reassignTo: Long): Result<Unit> = runCatching {
        val ids = repository.observeCategories().first().map { it.id }
        if (id !in ids) throw CategoryValidationException(CategoryError.NOT_FOUND)
        if (reassignTo == id || reassignTo !in ids) throw CategoryValidationException(CategoryError.INVALID_REPLACEMENT)
        repository.delete(id, reassignTo)
    }
}

private suspend fun validName(repository: CategoryRepository, name: String, ignoreId: Long?): String {
    val clean = name.trim()
    if (clean.isEmpty()) throw CategoryValidationException(CategoryError.EMPTY_NAME)
    val duplicated = repository.observeCategories().first()
        .any { it.id != ignoreId && it.name.equals(clean, ignoreCase = true) }
    if (duplicated) throw CategoryValidationException(CategoryError.DUPLICATE_NAME)
    return clean
}
