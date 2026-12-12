package com.micontabilidad.data.repository

import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.data.mapper.endDateOrNull
import com.micontabilidad.data.mapper.isRecurringFlag
import com.micontabilidad.data.mapper.movementRow
import com.micontabilidad.data.mapper.recurrenceInterval
import com.micontabilidad.data.mapper.recurrenceUnit
import com.micontabilidad.data.mapper.toMovements
import com.micontabilidad.domain.backup.BackupData
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.repository.BackupRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal class SqlBackupRepository(
    private val database: AccountingDatabase,
    private val dispatcher: CoroutineDispatcher,
) : BackupRepository {

    override suspend fun snapshot(): BackupData = withContext(dispatcher) {
        database.transactionWithResult {
            BackupData(
                categories = database.categoryQueries.selectAll { id, name, color -> Category(id, name, color) }
                    .executeAsList(),
                movements = database.movementQueries.selectAll(::movementRow).executeAsList().toMovements(),
                budgets = database.budgetQueries.selectAll { categoryId, cents -> Budget(categoryId, Money(cents)) }
                    .executeAsList(),
                settings = database.settingQueries.selectAll { key, value -> key to value }.executeAsList().toMap(),
            )
        }
    }

    override suspend fun restore(data: BackupData) = withContext(dispatcher) {
        database.transaction {
            database.budgetQueries.deleteAll()
            database.movementQueries.deleteAllAmountChanges()
            database.movementQueries.deleteAll()
            database.categoryQueries.deleteAll()
            database.settingQueries.deleteAll()
            data.categories.forEach { database.categoryQueries.insertWithId(it.id, it.name, it.color) }
            data.movements.forEach { movement ->
                database.movementQueries.insertWithId(
                    id = movement.id,
                    title = movement.title,
                    type = movement.type.name,
                    nature = movement.nature.name,
                    category_id = movement.categoryId,
                    start_date = movement.startDate.toString(),
                    is_recurring = movement.isRecurringFlag,
                    end_date = movement.endDateOrNull,
                    recurrence_unit = movement.recurrenceUnit,
                    recurrence_interval = movement.recurrenceInterval,
                )
                movement.amountHistory.forEach {
                    database.movementQueries.insertAmountChange(movement.id, it.effectiveFrom.toString(), it.amount.cents)
                }
            }
            data.budgets.forEach { database.budgetQueries.upsert(it.categoryId, it.limit.cents) }
            data.settings.forEach { (key, value) -> database.settingQueries.upsert(key, value) }
        }
    }
}
