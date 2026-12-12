package com.micontabilidad.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

internal class SqlSettingsRepository(
    database: AccountingDatabase,
    private val dispatcher: CoroutineDispatcher,
) : SettingsRepository {

    private val queries = database.settingQueries

    override fun observe(key: String): Flow<String?> =
        queries.selectByKey(key).asFlow().mapToOneOrNull(dispatcher)

    override suspend fun put(key: String, value: String) {
        withContext(dispatcher) { queries.upsert(key, value) }
    }

    override suspend fun remove(key: String) {
        withContext(dispatcher) { queries.deleteByKey(key) }
    }
}
