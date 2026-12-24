package com.micontabilidad.data

import com.micontabilidad.data.repository.SqlLedgerRepository
import com.micontabilidad.domain.model.Ledger
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.micontabilidad.data.db.AccountingDatabase
import com.micontabilidad.data.repository.SqlBackupRepository
import com.micontabilidad.data.repository.SqlBudgetRepository
import com.micontabilidad.data.repository.SqlCategoryRepository
import com.micontabilidad.data.repository.SqlMovementRepository
import com.micontabilidad.data.repository.SqlSettingsRepository
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SqlFeaturesTest {

    private class Db {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { AccountingDatabase.Schema.create(it) }
        val database = AccountingDatabase(driver)
        val ledgers = SqlLedgerRepository(database, Dispatchers.Unconfined)
        val movements = SqlMovementRepository(database, Dispatchers.Unconfined)
        val categories = SqlCategoryRepository(database, Dispatchers.Unconfined)
        val budgets = SqlBudgetRepository(database, Dispatchers.Unconfined)
        val settings = SqlSettingsRepository(database, Dispatchers.Unconfined)
        val backup = SqlBackupRepository(database, Dispatchers.Unconfined)

        init {
            // Un esquema nuevo no trae ninguna contabilidad: la 1 es la de casi todos los tests.
            database.ledgerQueries.insert("Personal")
        }
    }

    private val db = Db()

    private fun movement(
        title: String = "Gym",
        start: LocalDate = LocalDate(2027, 1, 10),
        recurrence: Recurrence = Recurrence.Monthly(),
        categoryId: Long = 1,
        cents: Long = 3000,
    ) = Movement(
        title = title,
        type = MovementType.EXPENSE,
        nature = MovementNature.FIXED,
        categoryId = categoryId,
        ledgerId = 1,
        startDate = start,
        recurrence = recurrence,
        amountHistory = listOf(AmountChange(start, Money(cents))),
    )

    @Test
    fun migratesFromVersionOneKeepingTheExistingData() = runTest {
        val old = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        listOf(
            "CREATE TABLE CategoryEntity (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE)",
            "INSERT INTO CategoryEntity (name) VALUES ('Casa')",
            """CREATE TABLE MovementEntity (
                id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, type TEXT NOT NULL, nature TEXT NOT NULL,
                category_id INTEGER NOT NULL REFERENCES CategoryEntity(id), start_date TEXT NOT NULL,
                is_recurring INTEGER NOT NULL, end_date TEXT)""",
            """CREATE TABLE AmountChangeEntity (
                movement_id INTEGER NOT NULL REFERENCES MovementEntity(id) ON DELETE CASCADE,
                effective_from TEXT NOT NULL, amount_cents INTEGER NOT NULL, PRIMARY KEY (movement_id, effective_from))""",
            "INSERT INTO MovementEntity VALUES (1, 'Netflix', 'EXPENSE', 'FIXED', 1, '2027-01-31', 1, '2027-12-31')",
            "INSERT INTO AmountChangeEntity VALUES (1, '2027-01-31', 1299)",
            "INSERT INTO MovementEntity VALUES (2, 'Compra', 'EXPENSE', 'VARIABLE', 1, '2027-02-03', 0, NULL)",
            "INSERT INTO AmountChangeEntity VALUES (2, '2027-02-03', 8700)",
        ).forEach { old.execute(null, it, 0) }

        AccountingDatabase.Schema.migrate(old, 1, AccountingDatabase.Schema.version)

        val database = AccountingDatabase(old)
        val movements = SqlMovementRepository(database, Dispatchers.Unconfined)
        assertEquals(Recurrence.Monthly(LocalDate(2027, 12, 31)), movements.getMovement(1)!!.recurrence)
        assertEquals(Money(1299), movements.getMovement(1)!!.amountAt(LocalDate(2027, 5, 1)))
        assertEquals(Recurrence.None, movements.getMovement(2)!!.recurrence)
        assertNull(SqlCategoryRepository(database, Dispatchers.Unconfined).observeCategories().first().single().color)
        // Las tablas nuevas existen y funcionan.
        SqlBudgetRepository(database, Dispatchers.Unconfined).set(1, 1, Money(5000))
        SqlSettingsRepository(database, Dispatchers.Unconfined).put("k", "v")
        assertEquals(3, AccountingDatabase.Schema.version)
    }

    @Test
    fun persistsWeeklyAndEveryNMonthsRecurrences() = runTest {
        val weekly = db.movements.save(movement(recurrence = Recurrence.Weekly(2, LocalDate(2027, 6, 30))))
        val quarterly = db.movements.save(movement(recurrence = Recurrence.everyMonths(3)))
        val yearly = db.movements.save(movement(recurrence = Recurrence.everyMonths(12, LocalDate(2030, 1, 9))))
        val monthly = db.movements.save(movement(recurrence = Recurrence.Monthly()))

        assertEquals(Recurrence.Weekly(2, LocalDate(2027, 6, 30)), db.movements.getMovement(weekly)!!.recurrence)
        assertEquals(Recurrence.EveryMonths(3), db.movements.getMovement(quarterly)!!.recurrence)
        assertEquals(Recurrence.EveryMonths(12, LocalDate(2030, 1, 9)), db.movements.getMovement(yearly)!!.recurrence)
        assertEquals(Recurrence.Monthly(), db.movements.getMovement(monthly)!!.recurrence)
    }

    @Test
    fun observesAWholeRangeOfMonths() = runTest {
        db.movements.save(movement(title = "Antes", start = LocalDate(2027, 1, 5), recurrence = Recurrence.None))
        db.movements.save(movement(title = "Dentro", start = LocalDate(2027, 5, 5), recurrence = Recurrence.None))
        db.movements.save(movement(title = "Despues", start = LocalDate(2027, 9, 5), recurrence = Recurrence.None))
        db.movements.save(movement(title = "Mensual", start = LocalDate(2027, 1, 5)))

        val titles = db.movements.observeMovementsBetween(1, YearMonth(2027, 4), YearMonth(2027, 6)).first()
            .map { it.title }.sorted()
        assertEquals(listOf("Dentro", "Mensual"), titles)
    }

    @Test
    fun categoriesCanBeAddedRenamedAndRecolored() = runTest {
        val id = db.categories.add("Gimnasio", 0xFF112233)
        db.categories.update(id, "Deporte", null)
        val stored = db.categories.observeCategories().first().first { it.id == id }
        assertEquals("Deporte", stored.name)
        assertNull(stored.color)

        db.categories.update(id, "Deporte", 0xFFAABBCC)
        assertEquals(0xFFAABBCC, db.categories.observeCategories().first().first { it.id == id }.color)
    }

    @Test
    fun deletingACategoryMovesItsMovementsAndDropsItsBudget() = runTest {
        val gym = db.categories.add("Gimnasio", null)
        val other = db.categories.observeCategories().first().first { it.name == "Otros" }.id
        val movementId = db.movements.save(movement(categoryId = gym))
        db.budgets.set(1, gym, Money(4000))
        db.budgets.set(1, other, Money(9000))

        db.categories.delete(gym, reassignTo = other)

        assertEquals(other, db.movements.getMovement(movementId)!!.categoryId)
        assertTrue(db.categories.observeCategories().first().none { it.id == gym })
        assertEquals(listOf(Budget(other, Money(9000))), db.budgets.observeBudgets(1).first())
    }

    @Test
    fun budgetsAreReplacedAndRemoved() = runTest {
        db.budgets.set(1, 1, Money(1000))
        db.budgets.set(1, 1, Money(2500))
        assertEquals(listOf(Budget(1, Money(2500))), db.budgets.observeBudgets(1).first())
        db.budgets.remove(1, 1)
        assertTrue(db.budgets.observeBudgets(1).first().isEmpty())
    }

    @Test
    fun settingsStoreAndRemoveValues() = runTest {
        assertNull(db.settings.observe("saldo").first())
        db.settings.put("saldo", "100")
        db.settings.put("saldo", "250")
        assertEquals("250", db.settings.observe("saldo").first())
        db.settings.remove("saldo")
        assertNull(db.settings.observe("saldo").first())
    }

    @Test
    fun migratesFromVersionTwoMovingEverythingToTheFirstLedger() = runTest {
        val old = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        listOf(
            "CREATE TABLE CategoryEntity (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE, color INTEGER)",
            "INSERT INTO CategoryEntity (name) VALUES ('Casa')",
            """CREATE TABLE MovementEntity (
                id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, type TEXT NOT NULL, nature TEXT NOT NULL,
                category_id INTEGER NOT NULL REFERENCES CategoryEntity(id), start_date TEXT NOT NULL,
                is_recurring INTEGER NOT NULL, end_date TEXT, recurrence_unit TEXT NOT NULL DEFAULT 'MONTH',
                recurrence_interval INTEGER NOT NULL DEFAULT 1)""",
            """CREATE TABLE AmountChangeEntity (
                movement_id INTEGER NOT NULL REFERENCES MovementEntity(id) ON DELETE CASCADE,
                effective_from TEXT NOT NULL, amount_cents INTEGER NOT NULL, PRIMARY KEY (movement_id, effective_from))""",
            """CREATE TABLE BudgetEntity (
                category_id INTEGER PRIMARY KEY REFERENCES CategoryEntity(id) ON DELETE CASCADE,
                limit_cents INTEGER NOT NULL)""",
            "CREATE TABLE SettingEntity (key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL)",
            "INSERT INTO MovementEntity VALUES (1, 'Luz', 'EXPENSE', 'FIXED', 1, '2027-01-05', 1, NULL, 'MONTH', 2)",
            "INSERT INTO AmountChangeEntity VALUES (1, '2027-01-05', 4500)",
            "INSERT INTO BudgetEntity VALUES (1, 9000)",
            "INSERT INTO SettingEntity VALUES ('forecast_starting_balance_cents', '-2500')",
        ).forEach { old.execute(null, it, 0) }

        AccountingDatabase.Schema.migrate(old, 2, AccountingDatabase.Schema.version)

        val database = AccountingDatabase(old)
        val ledgers = SqlLedgerRepository(database, Dispatchers.Unconfined)
        assertEquals(listOf(Ledger(1, "Mi contabilidad")), ledgers.observeLedgers().first())
        assertEquals(Money(-2500), ledgers.observeStartingBalance(1).first())
        val movement = SqlMovementRepository(database, Dispatchers.Unconfined).getMovement(1)!!
        assertEquals(1L, movement.ledgerId)
        assertEquals(Recurrence.EveryMonths(2), movement.recurrence)
        val budgets = SqlBudgetRepository(database, Dispatchers.Unconfined)
        assertEquals(listOf(Budget(1, Money(9000))), budgets.observeBudgets(1).first())
        assertNull(SqlSettingsRepository(database, Dispatchers.Unconfined).observe("forecast_starting_balance_cents").first())
    }

    @Test
    fun eachLedgerKeepsItsOwnDataAndDeletingItLeavesTheOthers() = runTest {
        val other = db.ledgers.add("Negocio")
        db.movements.save(movement(title = "Personal"))
        val business = db.movements.save(movement(title = "Negocio").copy(ledgerId = other))
        db.budgets.set(1, 1, Money(1000))
        db.budgets.set(other, 1, Money(2000))
        db.ledgers.setStartingBalance(other, Money(700))

        val month = YearMonth(2027, 1)
        assertEquals(listOf("Personal"), db.movements.observeMovementsIn(1, month).first().map { it.title })
        assertEquals(listOf("Negocio"), db.movements.observeMovementsIn(other, month).first().map { it.title })
        assertEquals(listOf(Budget(1, Money(2000))), db.budgets.observeBudgets(other).first())
        assertEquals(Money.ZERO, db.ledgers.observeStartingBalance(1).first())

        db.ledgers.delete(other)

        assertNull(db.movements.getMovement(business))
        assertTrue(db.budgets.observeBudgets(other).first().isEmpty())
        assertEquals(listOf("Personal"), db.movements.observeMovementsIn(1, month).first().map { it.title })
        assertEquals(listOf(Budget(1, Money(1000))), db.budgets.observeBudgets(1).first())
        assertEquals(listOf("Personal"), db.ledgers.observeLedgers().first().map { it.name })
    }

    @Test
    fun backupRestoreReplacesOnlyOneLedgerAndMatchesCategoriesByName() = runTest {
        val gym = db.categories.add("Gimnasio", 0xFF112233)
        db.movements.save(movement(title = "Gym", categoryId = gym).withAmountFrom(LocalDate(2027, 6, 1), Money(3500)))
        db.movements.save(movement(title = "Pádel", recurrence = Recurrence.Weekly(2), categoryId = gym))
        db.budgets.set(1, gym, Money(6000))
        db.ledgers.setStartingBalance(1, Money(12345))
        val snapshot = db.backup.snapshot(1)

        val other = Db()
        // En el destino el id de "Gimnasio" de la copia ya está ocupado por otra categoría.
        other.categories.add("Basura", null)
        val target = other.ledgers.add("Destino")
        other.movements.save(movement(title = "Se queda"))
        other.movements.save(movement(title = "Se borrará").copy(ledgerId = target))
        other.backup.restore(target, snapshot)

        val restored = other.backup.snapshot(target)
        assertEquals(listOf("Gym", "Pádel"), restored.movements.map { it.title })
        assertEquals(snapshot.movements.map { it.amountHistory }, restored.movements.map { it.amountHistory })
        val restoredGym = restored.categories.single { it.name == "Gimnasio" }
        assertTrue(restored.movements.all { it.categoryId == restoredGym.id })
        assertEquals(listOf(Budget(restoredGym.id, Money(6000))), restored.budgets)
        assertEquals(snapshot.settings, restored.settings)
        assertTrue(restored.categories.any { it.name == "Basura" })
        assertEquals(listOf("Se queda"), other.backup.snapshot(1).movements.map { it.title })
    }
}
