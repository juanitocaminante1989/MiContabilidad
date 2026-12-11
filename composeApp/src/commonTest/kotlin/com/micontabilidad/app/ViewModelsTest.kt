package com.micontabilidad.app

import app.cash.turbine.test
import com.micontabilidad.app.presentation.editor.EditorError
import com.micontabilidad.app.presentation.editor.MovementEditorViewModel
import com.micontabilidad.app.presentation.month.MonthViewModel
import com.micontabilidad.domain.model.Category
import com.micontabilidad.domain.model.Money
import com.micontabilidad.domain.model.Movement
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.DeleteMovementUseCase
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelsTest {

    private val dispatcher = StandardTestDispatcher()
    private val today = LocalDate(2027, 3, 15)
    private val dateProvider = DateProvider { today }
    private val movements = FakeMovementRepository()
    private val categories = object : CategoryRepository {
        override fun observeCategories(): Flow<List<Category>> = flowOf(listOf(Category(1, "Casa"), Category(2, "Streaming")))
        override suspend fun add(name: String): Long = 3
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun editor(id: Long? = null) = MovementEditorViewModel(
        movementId = id,
        initialDate = null,
        dateProvider = dateProvider,
        getMovement = GetMovementUseCase(movements),
        observeCategories = ObserveCategoriesUseCase(categories),
        saveMovement = SaveMovementUseCase(movements),
        changeAmountFromDate = ChangeAmountFromDateUseCase(movements),
        deleteMovement = DeleteMovementUseCase(movements),
    )

    @Test
    fun monthViewModelNavigatesBetweenMonths() = runTest(dispatcher) {
        val viewModel = MonthViewModel(ObserveMonthSummaryUseCase(movements, categories), dateProvider)
        viewModel.uiState.test {
            assertEquals(YearMonth(2027, 3), awaitItem().month)
            assertTrue(awaitItem().summary != null)
            viewModel.onNextMonth()
            val next = expectMostRecentAfterIdle()
            assertEquals(YearMonth(2027, 4), next.month)
            assertFalse(next.isCurrentMonth)
            viewModel.onCurrentMonth()
            assertEquals(YearMonth(2027, 3), expectMostRecentAfterIdle().month)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun editorCreatesRecurringMovement() = runTest(dispatcher) {
        val viewModel = editor()
        advanceUntilIdle()
        assertEquals(1L, viewModel.uiState.value.categoryId)

        viewModel.onTitleChange("Netflix")
        viewModel.onAmountChange("12,99")
        viewModel.onCategoryChange(2)
        viewModel.onRecurringChange(true)
        viewModel.onSave()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isFinished)
        val saved = movements.getMovement(1)!!
        assertEquals("Netflix", saved.title)
        assertEquals(Money(1299), saved.amountAt(today))
        assertTrue(saved.isRecurring)
    }

    @Test
    fun editorShowsErrorForInvalidAmount() = runTest(dispatcher) {
        val viewModel = editor()
        advanceUntilIdle()
        viewModel.onTitleChange("Luz")
        viewModel.onAmountChange("abc")
        viewModel.onSave()
        advanceUntilIdle()
        assertEquals(EditorError.InvalidAmount, viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isFinished)
    }

    @Test
    fun editorAppliesAmountChangeFromDate() = runTest(dispatcher) {
        val creator = editor()
        advanceUntilIdle()
        creator.onTitleChange("Gimnasio")
        creator.onAmountChange("30")
        creator.onRecurringChange(true)
        creator.onSave()
        advanceUntilIdle()

        val viewModel = editor(id = 1)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.canChangeAmountFromDate)
        viewModel.onAmountChangeDateChange(LocalDate(2027, 6, 1))
        viewModel.onAmountChangeAmountChange("35")
        viewModel.onApplyAmountChange()
        advanceUntilIdle()

        assertEquals(2, viewModel.uiState.value.amountHistory.size)
        val stored = movements.getMovement(1)!!
        assertEquals(Money(3000), stored.amountAt(LocalDate(2027, 5, 15)))
        assertEquals(Money(3500), stored.amountAt(LocalDate(2027, 6, 15)))
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<com.micontabilidad.app.presentation.month.MonthUiState>.expectMostRecentAfterIdle() =
        run {
            dispatcher.scheduler.advanceUntilIdle()
            expectMostRecentItem()
        }
}

private class FakeMovementRepository : MovementRepository {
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
