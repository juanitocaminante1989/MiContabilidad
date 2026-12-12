package com.micontabilidad.app

import com.micontabilidad.domain.backup.BackupData
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.repository.BackupRepository
import com.micontabilidad.domain.repository.BudgetRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.YearMonth

class FakeMovementRepository : MovementRepository {
    val items = MutableStateFlow<Map<Long, Movement>>(emptyMap())
    private var nextId = 1L

    override fun observeMovementsBetween(from: YearMonth, to: YearMonth): Flow<List<Movement>> =
        items.map { it.values.toList() }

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

class FakeCategoryRepository(
    initial: List<Category> = listOf(Category(1, "Casa"), Category(2, "Streaming"), Category(3, "Otros")),
) : CategoryRepository {
    val items = MutableStateFlow(initial)
    private var nextId = 100L

    override fun observeCategories(): Flow<List<Category>> = items

    override suspend fun add(name: String, color: Long?): Long {
        val id = nextId++
        items.value = items.value + Category(id, name, color)
        return id
    }

    override suspend fun update(id: Long, name: String, color: Long?) {
        items.value = items.value.map { if (it.id == id) it.copy(name = name, color = color) else it }
    }

    override suspend fun delete(id: Long, reassignTo: Long) {
        items.value = items.value.filterNot { it.id == id }
    }
}

class FakeBudgetRepository : BudgetRepository {
    val items = MutableStateFlow<List<Budget>>(emptyList())
    override fun observeBudgets(): Flow<List<Budget>> = items
    override suspend fun set(categoryId: Long, limit: Money) {
        items.value = items.value.filterNot { it.categoryId == categoryId } + Budget(categoryId, limit)
    }
    override suspend fun remove(categoryId: Long) {
        items.value = items.value.filterNot { it.categoryId == categoryId }
    }
}

class FakeSettingsRepository : SettingsRepository {
    private val values = MutableStateFlow<Map<String, String>>(emptyMap())
    override fun observe(key: String): Flow<String?> = values.map { it[key] }
    override suspend fun put(key: String, value: String) {
        values.value = values.value + (key to value)
    }
    override suspend fun remove(key: String) {
        values.value = values.value - key
    }
}

/** Copia de seguridad en memoria que construye su instantánea a partir de los otros fakes. */
class FakeBackupRepository(
    private val movements: FakeMovementRepository,
    private val categories: FakeCategoryRepository,
    private val budgets: FakeBudgetRepository,
) : BackupRepository {
    var restored: BackupData? = null

    override suspend fun snapshot() = BackupData(
        categories = categories.items.value,
        movements = movements.items.value.values.toList(),
        budgets = budgets.items.value,
        settings = emptyMap(),
    )

    override suspend fun restore(data: BackupData) {
        restored = data
    }
}
