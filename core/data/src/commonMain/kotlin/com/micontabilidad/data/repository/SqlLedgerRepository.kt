package com.micontabilidad.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.domain.model.Ledger
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.repository.LedgerRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

internal class SqlLedgerRepository(
    private val database: AccountingDatabase,
    private val dispatcher: CoroutineDispatcher,
) : LedgerRepository {

    private val queries = database.ledgerQueries

    override fun observeLedgers(): Flow<List<Ledger>> =
        queries.selectAll { id, name -> Ledger(id, name) }.asFlow().mapToList(dispatcher)

    override suspend fun add(name: String): Long = withContext(dispatcher) {
        queries.transactionWithResult {
            queries.insert(name)
            queries.lastInsertedId().executeAsOne()
        }
    }

    override suspend fun rename(id: Long, name: String) {
        withContext(dispatcher) { queries.rename(name, id) }
    }

    override suspend fun delete(id: Long) = withContext(dispatcher) {
        database.transaction {
            database.movementQueries.deleteAmountChangesByLedger(id)
            database.movementQueries.deleteByLedger(id)
            database.budgetQueries.deleteByLedger(id)
            queries.deleteById(id)
        }
    }

    override fun observeStartingBalance(id: Long): Flow<Money> =
        queries.selectStartingBalance(id).asFlow().mapToOneOrNull(dispatcher).map { Money(it ?: 0L) }

    override suspend fun setStartingBalance(id: Long, balance: Money) {
        withContext(dispatcher) { queries.updateStartingBalance(balance.cents, id) }
    }
}
