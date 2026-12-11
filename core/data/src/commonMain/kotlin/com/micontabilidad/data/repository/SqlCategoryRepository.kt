package com.micontabilidad.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.repository.CategoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

internal class SqlCategoryRepository(
    database: AccountingDatabase,
    private val dispatcher: CoroutineDispatcher,
) : CategoryRepository {

    private val queries = database.categoryQueries

    override fun observeCategories(): Flow<List<Category>> =
        queries.selectAll { id, name -> Category(id, name) }
            .asFlow()
            .mapToList(dispatcher)

    override suspend fun add(name: String): Long = withContext(dispatcher) {
        queries.transactionWithResult {
            queries.insert(name)
            queries.lastInsertedId().executeAsOne()
        }
    }
}
