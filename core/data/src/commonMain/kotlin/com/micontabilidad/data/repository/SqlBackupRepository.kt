package com.micontabilidad.data.repository

import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.data.mapper.endDateOrNull
import com.micontabilidad.data.mapper.isRecurringFlag
import com.micontabilidad.data.mapper.movementRow
import com.micontabilidad.data.mapper.recurrenceInterval
import com.micontabilidad.data.mapper.recurrenceUnit
import com.micontabilidad.data.mapper.toMovements
import com.micontabilidad.domain.backup.BackupData
import com.micontabilidad.domain.backup.STARTING_BALANCE_KEY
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

    override suspend fun snapshot(ledgerId: Long): BackupData = withContext(dispatcher) {
        database.transactionWithResult {
            val balance = database.ledgerQueries.selectStartingBalance(ledgerId).executeAsOneOrNull() ?: 0L
            BackupData(
                categories = categories(),
                movements = database.movementQueries.selectByLedger(ledgerId, ::movementRow)
                    .executeAsList().toMovements(),
                budgets = database.budgetQueries
                    .selectByLedger(ledgerId) { categoryId, cents -> Budget(categoryId, Money(cents)) }
                    .executeAsList(),
                settings = if (balance == 0L) emptyMap() else mapOf(STARTING_BALANCE_KEY to balance.toString()),
            )
        }
    }

    override suspend fun restore(ledgerId: Long, data: BackupData) = withContext(dispatcher) {
        database.transaction {
            database.budgetQueries.deleteByLedger(ledgerId)
            database.movementQueries.deleteAmountChangesByLedger(ledgerId)
            database.movementQueries.deleteByLedger(ledgerId)

            // Las categorías son comunes a todas las contabilidades: los ids de la copia se traducen.
            val byName = categories().associateTo(mutableMapOf()) { it.name.lowercase() to it.id }
            val categoryIds = data.categories.associate { category ->
                category.id to byName.getOrPut(category.name.lowercase()) {
                    database.categoryQueries.insert(category.name, category.color)
                    database.categoryQueries.lastInsertedId().executeAsOne()
                }
            }
            data.movements.forEach { movement ->
                database.movementQueries.insert(
                    title = movement.title,
                    type = movement.type.name,
                    nature = movement.nature.name,
                    category_id = categoryIds.getValue(movement.categoryId),
                    start_date = movement.startDate.toString(),
                    is_recurring = movement.isRecurringFlag,
                    end_date = movement.endDateOrNull,
                    recurrence_unit = movement.recurrenceUnit,
                    recurrence_interval = movement.recurrenceInterval,
                    ledger_id = ledgerId,
                )
                val id = database.movementQueries.lastInsertedId().executeAsOne()
                movement.amountHistory.forEach {
                    database.movementQueries.insertAmountChange(id, it.effectiveFrom.toString(), it.amount.cents)
                }
            }
            data.budgets.forEach {
                database.budgetQueries.upsert(ledgerId, categoryIds.getValue(it.categoryId), it.limit.cents)
            }
            val balance = data.settings[STARTING_BALANCE_KEY]?.toLongOrNull() ?: 0L
            database.ledgerQueries.updateStartingBalance(balance, ledgerId)
        }
    }

    private fun categories(): List<Category> =
        database.categoryQueries.selectAll { id, name, color -> Category(id, name, color) }.executeAsList()
}
