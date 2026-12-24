package com.micontabilidad.data.repository

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.data.mapper.endDateOrNull
import com.micontabilidad.data.mapper.isRecurringFlag
import com.micontabilidad.data.mapper.movementRow
import com.micontabilidad.data.mapper.recurrenceInterval
import com.micontabilidad.data.mapper.recurrenceUnit
import com.micontabilidad.data.mapper.toMovements
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.datetime.YearMonth

internal class SqlMovementRepository(
    database: AccountingDatabase,
    private val dispatcher: CoroutineDispatcher,
) : MovementRepository {

    private val queries = database.movementQueries

    override fun observeMovementsBetween(ledgerId: Long, from: YearMonth, to: YearMonth): Flow<List<Movement>> =
        queries.selectActiveBetween(
            ledgerId = ledgerId,
            monthEnd = to.lastDay.toString(),
            monthStart = from.firstDay.toString(),
            mapper = ::movementRow,
        )
            .asFlow()
            .mapToList(dispatcher)
            .map { it.toMovements() }

    override suspend fun getMovement(id: Long): Movement? = withContext(dispatcher) {
        queries.selectById(id, ::movementRow).executeAsList().toMovements().firstOrNull()
    }

    override suspend fun save(movement: Movement): Long = withContext(dispatcher) {
        queries.transactionWithResult {
            val id = if (movement.id == Movement.NO_ID) {
                queries.insert(
                    title = movement.title,
                    type = movement.type.name,
                    nature = movement.nature.name,
                    category_id = movement.categoryId,
                    start_date = movement.startDate.toString(),
                    is_recurring = movement.isRecurringFlag,
                    end_date = movement.endDateOrNull,
                    recurrence_unit = movement.recurrenceUnit,
                    recurrence_interval = movement.recurrenceInterval,
                    ledger_id = movement.ledgerId,
                )
                queries.lastInsertedId().executeAsOne()
            } else {
                queries.update(
                    title = movement.title,
                    type = movement.type.name,
                    nature = movement.nature.name,
                    category_id = movement.categoryId,
                    start_date = movement.startDate.toString(),
                    is_recurring = movement.isRecurringFlag,
                    end_date = movement.endDateOrNull,
                    recurrence_unit = movement.recurrenceUnit,
                    recurrence_interval = movement.recurrenceInterval,
                    id = movement.id,
                )
                movement.id
            }
            queries.deleteAmountChanges(id)
            movement.amountHistory.forEach { change ->
                queries.insertAmountChange(id, change.effectiveFrom.toString(), change.amount.cents)
            }
            id
        }
    }

    override suspend fun delete(id: Long) = withContext(dispatcher) {
        queries.transaction {
            queries.deleteAmountChanges(id)
            queries.deleteById(id)
        }
    }
}
