package com.micontabilidad.app

import com.micontabilidad.app.presentation.ledgers.LedgerDialog
import com.micontabilidad.app.presentation.ledgers.LedgersError
import com.micontabilidad.app.presentation.ledgers.LedgersViewModel
import com.micontabilidad.domain.model.Ledger
import com.micontabilidad.domain.model.LedgerError
import com.micontabilidad.domain.usecase.CreateLedgerUseCase
import com.micontabilidad.domain.usecase.DeleteLedgerUseCase
import com.micontabilidad.domain.usecase.ObserveLedgersUseCase
import com.micontabilidad.domain.usecase.RenameLedgerUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class LedgersViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val ledgers = FakeLedgerRepository(emptyList())

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = LedgersViewModel(
        ObserveLedgersUseCase(ledgers),
        CreateLedgerUseCase(ledgers),
        RenameLedgerUseCase(ledgers),
        DeleteLedgerUseCase(ledgers),
    )

    @Test
    fun createsRenamesAndDeletes() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onShowDialog(LedgerDialog.Create)
        viewModel.onConfirmName("Casa")
        viewModel.onConfirmName("Casa") // doble toque: no crea otra ni deja un error
        advanceUntilIdle()
        val created = viewModel.uiState.value.ledgers!!.single()
        assertNull(viewModel.uiState.value.dialog)
        assertNull(viewModel.uiState.value.error)

        viewModel.onShowDialog(LedgerDialog.Rename(created))
        viewModel.onConfirmName("Piso")
        advanceUntilIdle()
        assertEquals(listOf(Ledger(created.id, "Piso")), viewModel.uiState.value.ledgers)

        viewModel.onShowDialog(LedgerDialog.Delete(Ledger(created.id, "Piso")))
        viewModel.onConfirmDelete()
        advanceUntilIdle()
        assertEquals(emptyList(), viewModel.uiState.value.ledgers)
    }

    @Test
    fun anInvalidNameKeepsTheDialogOpenWithItsError() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onShowDialog(LedgerDialog.Create)
        viewModel.onConfirmName("   ")
        advanceUntilIdle()

        assertEquals(LedgerDialog.Create, viewModel.uiState.value.dialog)
        assertEquals(LedgersError.Validation(LedgerError.EMPTY_NAME), viewModel.uiState.value.error)
    }
}
