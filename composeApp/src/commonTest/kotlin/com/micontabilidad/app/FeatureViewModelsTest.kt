package com.micontabilidad.app

import com.micontabilidad.domain.usecase.ObserveLedgersUseCase
import com.micontabilidad.app.presentation.categories.CategoriesError
import com.micontabilidad.app.presentation.categories.CategoriesViewModel
import com.micontabilidad.app.presentation.editor.EditorError
import com.micontabilidad.app.presentation.editor.MovementEditorViewModel
import com.micontabilidad.app.presentation.editor.RecurrenceFrequency
import com.micontabilidad.app.presentation.month.MonthViewModel
import com.micontabilidad.app.presentation.stats.StatsViewModel
import com.micontabilidad.app.presentation.transfer.TransferMessage
import com.micontabilidad.app.presentation.transfer.TransferViewModel
import com.micontabilidad.domain.model.AmountChange
import com.micontabilidad.domain.model.Budget
import com.micontabilidad.domain.model.CategoryError
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.model.MovementNature
import com.micontabilidad.domain.model.MovementType
import com.micontabilidad.domain.model.Recurrence
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.AddCategoryUseCase
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.DeleteCategoryUseCase
import com.micontabilidad.domain.usecase.DeleteMovementUseCase
import com.micontabilidad.domain.usecase.ExportBackupUseCase
import com.micontabilidad.domain.usecase.ExportCsvUseCase
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.ImportBackupUseCase
import com.micontabilidad.domain.usecase.ImportCsvUseCase
import com.micontabilidad.domain.usecase.ObserveBudgetsUseCase
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.ObserveForecastUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.ObserveRemindersUseCase
import com.micontabilidad.domain.usecase.ObserveYearSummaryUseCase
import com.micontabilidad.domain.usecase.RemoveBudgetUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import com.micontabilidad.domain.usecase.SetBudgetUseCase
import com.micontabilidad.domain.usecase.SetStartingBalanceUseCase
import com.micontabilidad.domain.usecase.StopRecurrenceUseCase
import com.micontabilidad.domain.usecase.UpdateCategoryUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FeatureViewModelsTest {

    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate(2027, 3, 15)
    private val dateProvider = DateProvider { today }
    private val movements = FakeMovementRepository()
    private val categories = FakeCategoryRepository()
    private val budgets = FakeBudgetRepository()
    private val ledgers = FakeLedgerRepository()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Mantiene el flujo activo (los `stateIn` con WhileSubscribed solo calculan con suscriptores). */
    private fun <T> TestScope.keepAlive(flow: StateFlow<T>): StateFlow<T> {
        backgroundScope.launch { flow.collect { } }
        return flow
    }

    private fun movement(
        title: String,
        start: LocalDate,
        recurrence: Recurrence = Recurrence.Monthly(),
        type: MovementType = MovementType.EXPENSE,
        cents: Long = 1000,
        categoryId: Long = 1,
    ) = Movement(
        ledgerId = 1,
        title = title,
        type = type,
        nature = MovementNature.FIXED,
        categoryId = categoryId,
        startDate = start,
        recurrence = recurrence,
        amountHistory = listOf(AmountChange(start, Money(cents))),
    )

    private fun month() = MonthViewModel(
        1,
        ObserveMonthSummaryUseCase(movements, categories, budgets),
        ObserveCategoriesUseCase(categories),
        ObserveRemindersUseCase(movements, categories, budgets, dateProvider),
        dateProvider,
        ObserveLedgersUseCase(FakeLedgerRepository()),
    )

    private fun editor(id: Long? = null) = MovementEditorViewModel(
        ledgerId = 1,
        movementId = id,
        initialDate = null,
        dateProvider = dateProvider,
        getMovement = GetMovementUseCase(movements),
        observeCategories = ObserveCategoriesUseCase(categories),
        saveMovement = SaveMovementUseCase(movements, categories),
        changeAmountFromDate = ChangeAmountFromDateUseCase(movements),
        deleteMovement = DeleteMovementUseCase(movements),
        stopRecurrence = StopRecurrenceUseCase(movements),
    )

    // ---------- Pantalla principal ----------

    @Test
    fun monthFiltersByTextAndClearsThem() = runTest(dispatcher) {
        movements.save(movement("Netflix", LocalDate(2027, 1, 5), categoryId = 2))
        movements.save(movement("Alquiler", LocalDate(2027, 1, 1), categoryId = 1))
        val viewModel = month()
        val live = keepAlive(viewModel.uiState)
        advanceUntilIdle()
        assertEquals(2, live.value.summary!!.occurrences.size)

        viewModel.onQueryChange("netf")
        advanceUntilIdle()
        assertEquals(listOf("Netflix"), live.value.summary!!.occurrences.map { it.title })
        assertTrue(live.value.filter.isActive)

        viewModel.onClearFilters()
        advanceUntilIdle()
        assertEquals(2, live.value.summary!!.occurrences.size)
        assertEquals(3, live.value.categories.size)
    }

    @Test
    fun monthFiltersByTypeAndCategory() = runTest(dispatcher) {
        movements.save(movement("Netflix", LocalDate(2027, 1, 5), categoryId = 2))
        movements.save(movement("Sueldo", LocalDate(2027, 1, 1), type = MovementType.INCOME, cents = 100000, categoryId = 3))
        val viewModel = month()
        val live = keepAlive(viewModel.uiState)

        viewModel.onTypeFilterChange(MovementType.INCOME)
        advanceUntilIdle()
        assertEquals(listOf("Sueldo"), live.value.summary!!.occurrences.map { it.title })

        viewModel.onTypeFilterChange(null)
        viewModel.onCategoryFilterChange(2)
        advanceUntilIdle()
        assertEquals(listOf("Netflix"), live.value.summary!!.occurrences.map { it.title })
    }

    @Test
    fun monthShowsRemindersAndBudgetProgress() = runTest(dispatcher) {
        movements.save(movement("Luz", LocalDate(2027, 1, 17), cents = 3000, categoryId = 1)) // vence en 2 días
        budgets.set(1, 1, Money(2500))
        val live = keepAlive(month().uiState)
        advanceUntilIdle()

        val reminders = live.value.reminders!!
        assertEquals(listOf("Luz"), reminders.upcomingPayments.map { it.title })
        assertEquals(1, reminders.budgetAlerts.size)
        assertEquals(1, live.value.summary!!.budgets.size)
    }

    // ---------- Editor ----------

    @Test
    fun editorBuildsEachKindOfRecurrence() = runTest(dispatcher) {
        val expected = mapOf(
            RecurrenceFrequency.WEEKLY to Recurrence.Weekly(1),
            RecurrenceFrequency.MONTHLY to Recurrence.Monthly(),
            RecurrenceFrequency.QUARTERLY to Recurrence.EveryMonths(3),
            RecurrenceFrequency.SEMIANNUAL to Recurrence.EveryMonths(6),
            RecurrenceFrequency.YEARLY to Recurrence.EveryMonths(12),
        )
        expected.entries.forEachIndexed { index, (frequency, recurrence) ->
            val viewModel = editor()
            advanceUntilIdle()
            viewModel.onTitleChange("Mov $index")
            viewModel.onAmountChange("10")
            viewModel.onFrequencyChange(frequency)
            viewModel.onSave()
            advanceUntilIdle()
            assertEquals(recurrence, movements.getMovement(index + 1L)!!.recurrence, frequency.name)
        }
    }

    @Test
    fun editorAcceptsCustomIntervalsAndRejectsInvalidOnes() = runTest(dispatcher) {
        val viewModel = editor()
        advanceUntilIdle()
        viewModel.onTitleChange("Pádel")
        viewModel.onAmountChange("12")
        viewModel.onFrequencyChange(RecurrenceFrequency.EVERY_N_WEEKS)
        viewModel.onIntervalChange("0")
        viewModel.onSave()
        advanceUntilIdle()
        assertEquals(EditorError.InvalidInterval, viewModel.uiState.value.error)
        assertNull(movements.getMovement(1))

        viewModel.onIntervalChange("2")
        viewModel.onSave()
        advanceUntilIdle()
        assertEquals(Recurrence.Weekly(2), movements.getMovement(1)!!.recurrence)

        val monthsViewModel = editor()
        advanceUntilIdle()
        monthsViewModel.onTitleChange("Seguro")
        monthsViewModel.onAmountChange("100")
        monthsViewModel.onFrequencyChange(RecurrenceFrequency.EVERY_N_MONTHS)
        monthsViewModel.onIntervalChange("4")
        monthsViewModel.onSave()
        advanceUntilIdle()
        assertEquals(Recurrence.EveryMonths(4), movements.getMovement(2)!!.recurrence)
    }

    @Test
    fun editorLoadsTheFrequencyOfAnExistingMovement() = runTest(dispatcher) {
        movements.save(movement("Pádel", LocalDate(2027, 1, 4), Recurrence.Weekly(3, LocalDate(2027, 12, 31))))
        movements.save(movement("Seguro", LocalDate(2027, 1, 4), Recurrence.EveryMonths(12)))

        val weekly = editor(1)
        val yearly = editor(2)
        advanceUntilIdle()

        assertEquals(RecurrenceFrequency.EVERY_N_WEEKS, weekly.uiState.value.frequency)
        assertEquals("3", weekly.uiState.value.intervalText)
        assertEquals(LocalDate(2027, 12, 31), weekly.uiState.value.endDate)
        assertEquals(RecurrenceFrequency.YEARLY, yearly.uiState.value.frequency)
    }

    @Test
    fun editorStopsARecurringMovementFromADate() = runTest(dispatcher) {
        movements.save(movement("Gym", LocalDate(2027, 1, 10)))
        val viewModel = editor(1)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canStopRecurrence)

        viewModel.onStopFromChange(LocalDate(2027, 6, 10))
        viewModel.onStopRecurrence()
        advanceUntilIdle()

        assertEquals(LocalDate(2027, 6, 9), viewModel.uiState.value.endDate)
        assertEquals(LocalDate(2027, 6, 9), (movements.getMovement(1)!!.recurrence as Recurrence.Repeating).until)
        assertNull(viewModel.uiState.value.error)
    }

    @Test
    fun oneOffMovementsCannotBeStopped() = runTest(dispatcher) {
        movements.save(movement("Compra", LocalDate(2027, 1, 10), Recurrence.None))
        val viewModel = editor(1)
        advanceUntilIdle()
        assertTrue(!viewModel.uiState.value.canStopRecurrence)
    }

    // ---------- Categorías ----------

    private fun categoriesViewModel() = CategoriesViewModel(
        1,
        ObserveCategoriesUseCase(categories),
        ObserveBudgetsUseCase(budgets),
        AddCategoryUseCase(categories),
        UpdateCategoryUseCase(categories),
        DeleteCategoryUseCase(categories),
        SetBudgetUseCase(budgets),
        RemoveBudgetUseCase(budgets),
    )

    @Test
    fun categoriesListTheirBudgets() = runTest(dispatcher) {
        budgets.set(1, 2, Money(5000))
        val live = keepAlive(categoriesViewModel().uiState)
        advanceUntilIdle()
        assertEquals(Money(5000), live.value.items.first { it.category.id == 2L }.budget)
        assertNull(live.value.items.first { it.category.id == 1L }.budget)
    }

    @Test
    fun categoriesReportValidationErrors() = runTest(dispatcher) {
        val viewModel = categoriesViewModel()
        val live = keepAlive(viewModel.uiState)

        viewModel.onAdd("casa", null)
        advanceUntilIdle()
        assertEquals(CategoriesError.Validation(CategoryError.DUPLICATE_NAME), live.value.error)

        viewModel.onErrorShown()
        viewModel.onBudgetChange(1, "abc")
        advanceUntilIdle()
        assertEquals(CategoriesError.InvalidAmount, live.value.error)

        viewModel.onAdd("Gimnasio", 0xFF112233)
        advanceUntilIdle()
        assertNull(live.value.error)
        assertTrue(live.value.items.any { it.category.name == "Gimnasio" })
    }

    @Test
    fun budgetCanBeSetAndRemovedByClearingTheText() = runTest(dispatcher) {
        val viewModel = categoriesViewModel()
        val live = keepAlive(viewModel.uiState)

        viewModel.onBudgetChange(1, "250,50")
        advanceUntilIdle()
        assertEquals(listOf(Budget(1, Money(25050))), budgets.items.value)

        viewModel.onBudgetChange(1, "")
        advanceUntilIdle()
        assertTrue(budgets.items.value.isEmpty())
        assertNull(live.value.error)
    }

    @Test
    fun deletingACategoryNeedsAReplacement() = runTest(dispatcher) {
        val viewModel = categoriesViewModel()
        val live = keepAlive(viewModel.uiState)

        viewModel.onDelete(1, reassignTo = 1)
        advanceUntilIdle()
        assertEquals(CategoriesError.Validation(CategoryError.INVALID_REPLACEMENT), live.value.error)

        viewModel.onDelete(1, reassignTo = 3)
        advanceUntilIdle()
        assertTrue(live.value.items.none { it.category.id == 1L })
    }

    // ---------- Estadísticas ----------

    private fun stats() = StatsViewModel(
        1,
        dateProvider,
        ObserveYearSummaryUseCase(movements, categories),
        ObserveForecastUseCase(movements, ledgers, dateProvider),
        SetStartingBalanceUseCase(ledgers),
    )

    @Test
    fun statsShowTheYearAndNavigateBetweenYears() = runTest(dispatcher) {
        movements.save(movement("Netflix", LocalDate(2027, 1, 5), cents = 1000))
        val viewModel = stats()
        val live = keepAlive(viewModel.uiState)
        advanceUntilIdle()
        assertEquals(2027, live.value.year)
        assertEquals(Money(12000), live.value.summary!!.totalExpense)

        viewModel.onPreviousYear()
        advanceUntilIdle()
        assertEquals(2026, live.value.year)
        assertEquals(Money.ZERO, live.value.summary!!.totalExpense)
    }

    @Test
    fun statsStoreTheStartingBalanceAndFlagInvalidOnes() = runTest(dispatcher) {
        val viewModel = stats()
        val live = keepAlive(viewModel.uiState)
        advanceUntilIdle()

        viewModel.onStartingBalanceChange("1.2.3")
        advanceUntilIdle()
        assertTrue(live.value.balanceError)

        viewModel.onStartingBalanceChange("-80,50")
        advanceUntilIdle()
        assertTrue(!live.value.balanceError)
        assertEquals(Money(-8050), live.value.forecast!!.startingBalance)
        assertEquals(12, live.value.forecast!!.months.size)
    }

    // ---------- Copia y exportación ----------

    private fun transfer(): Pair<TransferViewModel, FakeBackupRepository> {
        val backup = FakeBackupRepository(movements, categories, budgets)
        val summary = ObserveYearSummaryUseCase(movements, categories)
        return TransferViewModel(
            1,
            dateProvider,
            ExportBackupUseCase(backup),
            ImportBackupUseCase(backup),
            ExportCsvUseCase(summary),
            ImportCsvUseCase(movements, categories),
        ) to backup
    }

    @Test
    fun transferBuildsFileNamesAndContents() = runTest(dispatcher) {
        movements.save(movement("Netflix", LocalDate(2027, 1, 5)))
        val (viewModel, _) = transfer()
        assertEquals("micontabilidad-2027-03-15.json", viewModel.backupFileName())
        assertEquals("micontabilidad-2027.csv", viewModel.csvFileName())
        assertTrue("Netflix" in viewModel.backupContent()!!)
        assertTrue("Netflix" in viewModel.csvContent()!!)
        viewModel.onPreviousYear()
        assertEquals("micontabilidad-2026.csv", viewModel.csvFileName())
    }

    @Test
    fun restoringABackupNeedsConfirmation() = runTest(dispatcher) {
        movements.save(movement("Netflix", LocalDate(2027, 1, 5)))
        val (viewModel, backup) = transfer()
        val json = viewModel.backupContent()!!

        viewModel.onBackupFileRead(json)
        assertEquals(json, viewModel.uiState.value.pendingBackup)
        assertNull(backup.restored)

        viewModel.onConfirmRestore()
        advanceUntilIdle()
        assertNotNull(backup.restored)
        assertIs<TransferMessage.BackupRestored>(viewModel.uiState.value.message)
        assertNull(viewModel.uiState.value.pendingBackup)
    }

    @Test
    fun invalidBackupFilesAreReportedWithoutRestoring() = runTest(dispatcher) {
        val (viewModel, backup) = transfer()
        viewModel.onBackupFileRead("esto no es una copia")
        viewModel.onConfirmRestore()
        advanceUntilIdle()
        assertEquals(TransferMessage.InvalidBackup, viewModel.uiState.value.message)
        assertNull(backup.restored)
    }

    @Test
    fun importingACsvShowsAPreviewFirst() = runTest(dispatcher) {
        val (viewModel, _) = transfer()
        viewModel.onCsvFileRead("Fecha;Concepto;Importe\n15/03/2027;Mercadona;-45,30\n16/03/2027;Nómina;1500,00\nTotal;;\n")
        advanceUntilIdle()
        val preview = viewModel.uiState.value.csvPreview!!
        assertEquals(2, preview.newRows.size)
        assertEquals(1, preview.parsed.ignored)
        assertTrue(movements.items.value.isEmpty())

        viewModel.onConfirmCsvImport()
        advanceUntilIdle()
        assertEquals(2, movements.items.value.size)
        assertEquals(TransferMessage.CsvImported(imported = 2, duplicates = 0, ignored = 1), viewModel.uiState.value.message)

        viewModel.onMessageShown()
        viewModel.onCsvFileRead("Fecha;Concepto;Importe\n15/03/2027;Mercadona;-45,30\n")
        advanceUntilIdle()
        // Todo duplicado: el diálogo permite ver el resultado, pero no hay nada nuevo que importar.
        assertTrue(viewModel.uiState.value.csvPreview!!.newRows.isEmpty())
    }

    @Test
    fun anEmptyCsvIsReportedAndCancelledPickersDoNothing() = runTest(dispatcher) {
        val (viewModel, _) = transfer()
        viewModel.onCsvFileRead("solo texto sin movimientos\n")
        advanceUntilIdle()
        assertEquals(TransferMessage.NothingToImport, viewModel.uiState.value.message)

        viewModel.onMessageShown()
        viewModel.onCsvFileRead(null)
        viewModel.onBackupFileRead(null)
        viewModel.onBackupSaved(saved = false)
        assertNull(viewModel.uiState.value.message)
        assertNull(viewModel.uiState.value.pendingBackup)
        viewModel.onBackupSaved(saved = true)
        assertEquals(TransferMessage.BackupSaved, viewModel.uiState.value.message)
    }
}
