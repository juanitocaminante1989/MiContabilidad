package com.micontabilidad.domain

import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.repository.MovementRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

fun euros(value: Int) = Money(value * 100L)

fun movement(
    id: Long = 1,
    title: String = "Netflix",
    type: MovementType = MovementType.EXPENSE,
    start: LocalDate = LocalDate(2027, 1, 31),
    recurrence: Recurrence = Recurrence.Monthly(),
    amount: Money = euros(10),
    categoryId: Long = 1,
) = Movement(
    id = id,
    title = title,
    type = type,
    nature = MovementNature.FIXED,
    categoryId = categoryId,
    startDate = start,
    recurrence = recurrence,
    amountHistory = listOf(AmountChange(start, amount)),
)

class InMemoryMovementRepository : MovementRepository {
    private val items = MutableStateFlow<Map<Long, Movement>>(emptyMap())
    private var nextId = 1L

    override fun observeMovementsIn(month: YearMonth): Flow<List<Movement>> = items.map { it.values.toList() }

    override suspend fun getMovement(id: Long): Movement? = items.value[id]

    override suspend fun save(movement: Movement): Long {
        val id = if (movement.id == Movement.NO_ID) nextId++ else movement.id
        items.value = items.value + (id to movement.copy(id = id))
        return id
    }

    override suspend fun delete(id: Long) {
        items.value = items.value - id
    }
}
