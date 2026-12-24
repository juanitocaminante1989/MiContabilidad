package com.micontabilidad.assistant

import com.micontabilidad.domain.repository.LedgerRepository
import com.micontabilidad.domain.model.Ledger
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.model.GenerationRequest
import com.micontabilidad.assistant.model.ModelReply
import com.micontabilidad.assistant.model.ToolCall
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.repository.BudgetRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

fun euros(value: Int) = Money(value * 100L)

fun movement(
    id: Long = 1,
    ledgerId: Long = 1,
    title: String = "Netflix",
    type: MovementType = MovementType.EXPENSE,
    start: LocalDate = LocalDate(2027, 1, 10),
    recurrence: Recurrence = Recurrence.Monthly(),
    amount: Money = euros(10),
    categoryId: Long = 1,
) = Movement(
    id = id,
    ledgerId = ledgerId,
    title = title,
    type = type,
    nature = MovementNature.FIXED,
    categoryId = categoryId,
    startDate = start,
    recurrence = recurrence,
    amountHistory = listOf(AmountChange(start, amount)),
)

fun args(vararg pairs: Pair<String, Any?>) = JsonObject(
    pairs.associate { (key, value) ->
        key to when (value) {
            null -> kotlinx.serialization.json.JsonNull
            is Number -> JsonPrimitive(value)
            is Boolean -> JsonPrimitive(value)
            else -> JsonPrimitive(value.toString())
        }
    },
)

/** Modelo guionizado: devuelve las respuestas en orden y guarda las peticiones recibidas. */
class ScriptedLanguageModel(vararg replies: ModelReply) : LocalLanguageModel {
    private val pending = ArrayDeque(replies.toList())
    val requests = mutableListOf<GenerationRequest>()

    override suspend fun generate(request: GenerationRequest): ModelReply {
        requests += request
        return pending.removeFirstOrNull() ?: ModelReply.ToolCalls(listOf(ToolCall("loop", "categorias", JsonObject(emptyMap()))))
    }
}

fun toolCall(name: String, arguments: JsonObject = JsonObject(emptyMap()), id: String = name) =
    ModelReply.ToolCalls(listOf(ToolCall(id, name, arguments)))

class InMemoryMovementRepository(initial: List<Movement> = emptyList()) : MovementRepository {
    private val items = MutableStateFlow(initial.associateBy { it.id })
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    val all: List<Movement> get() = items.value.values.toList()

    override fun observeMovementsBetween(ledgerId: Long, from: YearMonth, to: YearMonth): Flow<List<Movement>> =
        items.map { all -> all.values.filter { it.ledgerId == ledgerId } }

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

class InMemoryCategoryRepository(
    initial: List<Category> = listOf(Category(1, "Streaming"), Category(2, "Nómina"), Category(3, "Supermercados")),
) : CategoryRepository {
    private val items = MutableStateFlow(initial)
    override fun observeCategories(): Flow<List<Category>> = items
    override suspend fun add(name: String, color: Long?): Long = error("No usado")
    override suspend fun update(id: Long, name: String, color: Long?) = error("No usado")
    override suspend fun delete(id: Long, reassignTo: Long) = error("No usado")
}

class InMemoryBudgetRepository(initial: List<Budget> = emptyList()) : BudgetRepository {
    /** Presupuestos de la contabilidad 1, que es la que usan casi todos los tests. */
    val items = MutableStateFlow<List<Budget>>(initial)
    private val others = MutableStateFlow<Map<Long, List<Budget>>>(emptyMap())

    override fun observeBudgets(ledgerId: Long): Flow<List<Budget>> =
        if (ledgerId == 1L) items else others.map { it[ledgerId].orEmpty() }

    override suspend fun set(ledgerId: Long, categoryId: Long, limit: Money) =
        change(ledgerId) { list -> list.filterNot { it.categoryId == categoryId } + Budget(categoryId, limit) }

    override suspend fun remove(ledgerId: Long, categoryId: Long) =
        change(ledgerId) { list -> list.filterNot { it.categoryId == categoryId } }

    private fun change(ledgerId: Long, block: (List<Budget>) -> List<Budget>) {
        if (ledgerId == 1L) {
            items.value = block(items.value)
        } else {
            others.value = others.value + (ledgerId to block(others.value[ledgerId].orEmpty()))
        }
    }
}

class InMemorySettingsRepository : SettingsRepository {
    private val items = MutableStateFlow<Map<String, String>>(emptyMap())
    override fun observe(key: String): Flow<String?> = items.map { it[key] }
    override suspend fun put(key: String, value: String) {
        items.value = items.value + (key to value)
    }
    override suspend fun remove(key: String) {
        items.value = items.value - key
    }
}

class InMemoryLedgerRepository(initial: List<Ledger> = listOf(Ledger(1, "Personal"))) : LedgerRepository {
    val items = MutableStateFlow(initial)
    private val balances = MutableStateFlow<Map<Long, Money>>(emptyMap())
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1

    override fun observeLedgers(): Flow<List<Ledger>> = items

    override suspend fun add(name: String): Long {
        val id = nextId++
        items.value = items.value + Ledger(id, name)
        return id
    }

    override suspend fun rename(id: Long, name: String) {
        items.value = items.value.map { if (it.id == id) it.copy(name = name) else it }
    }

    override suspend fun delete(id: Long) {
        items.value = items.value.filterNot { it.id == id }
    }

    override fun observeStartingBalance(id: Long): Flow<Money> = balances.map { it[id] ?: Money(0) }

    override suspend fun setStartingBalance(id: Long, balance: Money) {
        balances.value = balances.value + (id to balance)
    }
}
