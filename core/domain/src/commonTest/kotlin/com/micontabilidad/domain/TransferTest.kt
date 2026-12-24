package com.micontabilidad.domain

import com.micontabilidad.domain.backup.BackupCodec
import com.micontabilidad.domain.backup.BackupData
import com.micontabilidad.domain.backup.BackupFormatException
import com.micontabilidad.domain.csv.BankCsvParser
import com.micontabilidad.domain.csv.Csv
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.repository.BackupRepository
import com.micontabilidad.domain.usecase.ExportBackupUseCase
import com.micontabilidad.domain.usecase.ExportCsvUseCase
import com.micontabilidad.domain.usecase.ImportBackupUseCase
import com.micontabilidad.domain.usecase.ImportCsvUseCase
import com.micontabilidad.domain.usecase.ObserveYearSummaryUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransferTest {

    private val categories = InMemoryCategoryRepository(listOf(Category(1, "Casa"), Category(2, "Otros")))
    private val movements = InMemoryMovementRepository()

    private class FakeBackupRepository(var data: BackupData) : BackupRepository {
        var restored: BackupData? = null
        override suspend fun snapshot(ledgerId: Long) = data
        override suspend fun restore(ledgerId: Long, data: BackupData) {
            restored = data
        }
    }

    private fun sampleData(): BackupData {
        val start = LocalDate(2027, 1, 10)
        return BackupData(
            categories = listOf(Category(1, "Casa", 0xFF112233), Category(2, "Ocio")),
            movements = listOf(
                movement(id = 1, title = "Alquiler", start = start, amount = euros(500), categoryId = 1)
                    .withAmountFrom(LocalDate(2027, 6, 1), euros(520)),
                movement(id = 2, title = "Seguro", start = start, recurrence = Recurrence.everyMonths(12, LocalDate(2030, 1, 9)), categoryId = 1),
                movement(id = 3, title = "Trimestre", start = start, recurrence = Recurrence.everyMonths(3), categoryId = 2),
                movement(id = 4, title = "Pádel", start = start, recurrence = Recurrence.Weekly(2, LocalDate(2027, 12, 31)), categoryId = 2),
                movement(id = 5, title = "Regalo \"especial\"", type = MovementType.INCOME, start = start, recurrence = Recurrence.None, categoryId = 2),
            ),
            budgets = listOf(Budget(2, euros(80))),
            settings = mapOf("forecast_starting_balance_cents" to "12345"),
        )
    }

    // ---------- Copia de seguridad ----------

    @Test
    fun backupSurvivesAJsonRoundTrip() {
        val data = sampleData()
        assertEquals(data.withoutLedger(), BackupCodec.decode(BackupCodec.encode(data)))
    }

    @Test
    fun backupRejectsGarbageFutureVersionsAndDanglingCategories() {
        assertFailsWith<BackupFormatException> { BackupCodec.decode("esto no es json") }
        assertFailsWith<BackupFormatException> { BackupCodec.decode("""{"version":1}""") }
        val future = BackupCodec.encode(sampleData()).replace("\"version\": 1", "\"version\": 99")
        assertFailsWith<BackupFormatException> { BackupCodec.decode(future) }
        val dangling = BackupCodec.encode(sampleData()).replace("\"categoryId\": 2", "\"categoryId\": 77")
        assertFailsWith<BackupFormatException> { BackupCodec.decode(dangling) }
    }

    @Test
    fun importBackupRestoresOnlyWhenTheFileIsValid() = runTest {
        val repository = FakeBackupRepository(sampleData())
        val json = ExportBackupUseCase(repository)(1)
        val import = ImportBackupUseCase(repository)

        val result = import(1, json).getOrThrow()
        assertEquals(2, result.categories)
        assertEquals(5, result.movements)
        assertEquals(sampleData().withoutLedger(), repository.restored)

        repository.restored = null
        assertTrue(import(1, "{}").isFailure)
        assertNull(repository.restored)
    }

    // ---------- CSV ----------

    @Test
    fun csvHandlesQuotesDelimitersAndLineBreaks() {
        val text = "a;\"b;c\";\"d \"\"q\"\"\"\r\nx;y;z\n\n"
        assertEquals(listOf(listOf("a", "b;c", "d \"q\""), listOf("x", "y", "z")), Csv.parse(text))
        val parsed = Csv.parse(text)
        assertEquals(parsed, Csv.parse(Csv.format(parsed)))
        assertEquals('\t', Csv.detectDelimiter("a\tb\tc"))
        assertEquals(',', Csv.detectDelimiter("\"a;b\",c,d"))
        assertEquals("a;\"b;c\"\r\n", Csv.format(listOf(listOf("a", "b;c"))))
    }

    @Test
    fun parsesSpanishAndEnglishAmounts() {
        fun cents(text: String) = BankCsvParser.parseAmountCents(text)
        assertEquals(123456L, cents("1.234,56"))
        assertEquals(123456L, cents("1,234.56"))
        assertEquals(-1250L, cents("-12,5"))
        assertEquals(-1250L, cents("(12,50)"))
        assertEquals(1200L, cents("12 €"))
        assertEquals(123400L, cents("1.234"))
        assertEquals(1250L, cents("12.5"))
        assertNull(cents("abc"))
        assertNull(cents(""))
    }

    @Test
    fun parsesCommonDateFormats() {
        assertEquals(LocalDate(2027, 3, 15), BankCsvParser.parseDate("15/03/2027"))
        assertEquals(LocalDate(2027, 3, 15), BankCsvParser.parseDate("15-03-27"))
        assertEquals(LocalDate(2027, 3, 15), BankCsvParser.parseDate("2027-03-15T10:00:00"))
        assertNull(BankCsvParser.parseDate("31/02/2027"))
        assertNull(BankCsvParser.parseDate("hoy"))
    }

    @Test
    fun bankCsvWithSignedAmountColumn() {
        val result = BankCsvParser.parse(
            """
            Fecha;Concepto;Importe;Saldo
            15/03/2027;Mercadona;-45,30;1.000,00
            16/03/2027;Nómina;1.500,00;2.500,00
            Total;;;
            """.trimIndent(),
        )
        assertEquals(2, result.rows.size)
        assertEquals(1, result.ignored)
        with(result.rows[0]) {
            assertEquals(LocalDate(2027, 3, 15), date)
            assertEquals("Mercadona", title)
            assertEquals(MovementType.EXPENSE, type)
            assertEquals(Money(4530), amount)
        }
        assertEquals(MovementType.INCOME, result.rows[1].type)
        assertEquals(Money(150000), result.rows[1].amount)
    }

    @Test
    fun bankCsvWithSeparateDebitAndCreditColumns() {
        val result = BankCsvParser.parse(
            "Fecha operación,Descripción,Cargo,Abono\n2027-03-01,Luz,\"50,00\",\n2027-03-02,Devolución,,12.5\n",
        )
        assertEquals(listOf(MovementType.EXPENSE, MovementType.INCOME), result.rows.map { it.type })
        assertEquals(listOf(Money(5000), Money(1250)), result.rows.map { it.amount })
    }

    @Test
    fun bankCsvWithoutHeaderUsesPositionalColumns() {
        val result = BankCsvParser.parse("15/03/2027;Cafetería;-2,50\n")
        assertEquals(Money(250), result.rows.single().amount)
        assertEquals(MovementType.EXPENSE, result.rows.single().type)
    }

    @Test
    fun importSkipsMovementsThatWereAlreadyImported() = runTest {
        val csv = "Fecha;Concepto;Importe\n15/03/2027;Mercadona;-45,30\n16/03/2027;Nómina;1500,00\n15/03/2027;Mercadona;-45,30\n"
        val import = ImportCsvUseCase(movements, categories)

        val first = import.preview(1, csv)
        assertEquals(2, first.newRows.size) // el tercero es una repetición dentro del propio archivo
        assertEquals(1, first.duplicates)
        assertEquals(2, import(1, first.newRows).getOrThrow())

        val saved = movements.observeMovementsIn(1, YearMonth(2027, 3)).first()
        assertEquals(listOf("Mercadona", "Nómina"), saved.map { it.title }.sorted())

        val second = import.preview(1, csv)
        assertTrue(second.newRows.isEmpty())
        assertEquals(3, second.duplicates)
    }

    @Test
    fun importedMovementsUseTheOthersCategoryAndAreOneOffVariable() = runTest {
        val import = ImportCsvUseCase(movements, categories)
        import(1, import.preview(1, "15/03/2027;Cafetería;-2,50\n").newRows).getOrThrow()
        val stored = movements.getMovement(1)!!
        assertEquals(2L, stored.categoryId)
        assertFalse(stored.isRecurring)
        assertEquals(listOf(AmountChange(LocalDate(2027, 3, 15), Money(250))), stored.amountHistory)
    }

    @Test
    fun exportsTheYearAsExcelFriendlyCsv() = runTest {
        movements.save(movement(id = 0, title = "Netflix", start = LocalDate(2027, 1, 31), amount = euros(10), categoryId = 1))
        val csv = ExportCsvUseCase(ObserveYearSummaryUseCase(movements, categories))(1, 2027)

        assertTrue(csv.startsWith(Csv.BOM + "Fecha;Título;Tipo;Naturaleza;Categoría;Recurrente;Importe\r\n"))
        assertTrue("2027-01-31;Netflix;Gasto;Fijo;Casa;Sí;-10,00" in csv)
        assertEquals(1 + 12, Csv.parse(csv).size)
    }

    private fun BackupData.withoutLedger() = copy(movements = movements.map { it.copy(ledgerId = 0) })
}
