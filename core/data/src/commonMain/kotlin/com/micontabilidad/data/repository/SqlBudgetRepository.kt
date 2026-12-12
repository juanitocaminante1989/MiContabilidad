package com.micontabilidad.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.repository.BudgetRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

internal class SqlBudgetRepository(
    database: AccountingDatabase,
    private val dispatcher: CoroutineDispatcher,
) : BudgetRepository {

    private val queries = database.budgetQueries

    override fun observeBudgets(): Flow<List<Budget>> =
        queries.selectAll { categoryId, limitCents -> Budget(categoryId, Money(limitCents)) }
            .asFlow()
            .mapToList(dispatcher)

    override suspend fun set(categoryId: Long, limit: Money) {
        withContext(dispatcher) { queries.upsert(categoryId, limit.cents) }
    }

    override suspend fun remove(categoryId: Long) {
        withContext(dispatcher) { queries.deleteByCategory(categoryId) }
    }
}
