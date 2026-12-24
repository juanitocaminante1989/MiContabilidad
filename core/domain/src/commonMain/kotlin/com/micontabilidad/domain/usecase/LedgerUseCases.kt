package com.micontabilidad.domain.usecase

import com.micontabilidad.domain.model.Ledger
import com.micontabilidad.domain.model.LedgerError
import com.micontabilidad.domain.model.LedgerValidationException
import com.micontabilidad.domain.repository.LedgerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class ObserveLedgersUseCase(private val repository: LedgerRepository) {
    operator fun invoke(): Flow<List<Ledger>> = repository.observeLedgers()
}

class CreateLedgerUseCase(private val repository: LedgerRepository) {
    suspend operator fun invoke(name: String): Result<Long> = runCatching {
        repository.add(validName(repository, name, ignoreId = null))
    }
}

class RenameLedgerUseCase(private val repository: LedgerRepository) {
    suspend operator fun invoke(id: Long, name: String): Result<Unit> = runCatching {
        requireExists(repository, id)
        repository.rename(id, validName(repository, name, ignoreId = id))
    }
}

class DeleteLedgerUseCase(private val repository: LedgerRepository) {
    suspend operator fun invoke(id: Long): Result<Unit> = runCatching {
        requireExists(repository, id)
        repository.delete(id)
    }
}

private suspend fun requireExists(repository: LedgerRepository, id: Long) {
    if (repository.observeLedgers().first().none { it.id == id }) {
        throw LedgerValidationException(LedgerError.NOT_FOUND)
    }
}

private suspend fun validName(repository: LedgerRepository, name: String, ignoreId: Long?): String {
    val clean = name.trim()
    if (clean.isEmpty()) throw LedgerValidationException(LedgerError.EMPTY_NAME)
    val duplicated = repository.observeLedgers().first()
        .any { it.id != ignoreId && it.name.equals(clean, ignoreCase = true) }
    if (duplicated) throw LedgerValidationException(LedgerError.DUPLICATE_NAME)
    return clean
}
