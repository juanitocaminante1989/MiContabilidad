package com.micontabilidad.app

import com.micontabilidad.app.presentation.settings.SettingsViewModel
import com.micontabilidad.app.presentation.ledgers.LedgersViewModel
import org.koin.core.parameter.parametersOf
import com.micontabilidad.domain.repository.LedgerRepository
import com.micontabilidad.app.presentation.assistant.AssistantViewModel
import com.micontabilidad.assistant.di.assistantModule
import com.micontabilidad.app.di.domainModule
import com.micontabilidad.app.di.presentationModule
import com.micontabilidad.app.presentation.categories.CategoriesViewModel
import com.micontabilidad.app.presentation.editor.MovementEditorViewModel
import com.micontabilidad.app.presentation.month.MonthViewModel
import com.micontabilidad.app.presentation.stats.StatsViewModel
import com.micontabilidad.app.presentation.transfer.TransferViewModel
import com.micontabilidad.domain.repository.BackupRepository
import com.micontabilidad.domain.repository.BudgetRepository
import com.micontabilidad.domain.repository.CategoryRepository
import com.micontabilidad.domain.repository.MovementRepository
import com.micontabilidad.domain.repository.SettingsRepository
import com.micontabilidad.domain.usecase.ObserveRemindersUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertNotNull

/** Comprueba que todo lo registrado en Koin se puede construir, con repositorios falsos en lugar de la base de datos. */
@OptIn(ExperimentalCoroutinesApi::class)
class DiGraphTest {

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun everyViewModelAndUseCaseCanBeResolved() {
        val movements = FakeMovementRepository()
        val categories = FakeCategoryRepository()
        val budgets = FakeBudgetRepository()
        val fakes = module {
            single<MovementRepository> { movements }
            single<CategoryRepository> { categories }
            single<BudgetRepository> { budgets }
            single<SettingsRepository> { FakeSettingsRepository() }
            single<LedgerRepository> { FakeLedgerRepository() }
            single<BackupRepository> { FakeBackupRepository(movements, categories, budgets) }
        }
        val koin = koinApplication { modules(fakes, domainModule, assistantModule, presentationModule) }.koin

        assertNotNull(koin.get<LedgersViewModel>())
        assertNotNull(koin.get<SettingsViewModel>())
        assertNotNull(koin.get<MonthViewModel> { parametersOf(1L) })
        assertNotNull(koin.get<CategoriesViewModel> { parametersOf(1L) })
        assertNotNull(koin.get<StatsViewModel> { parametersOf(1L) })
        assertNotNull(koin.get<TransferViewModel> { parametersOf(1L) })
        assertNotNull(koin.get<AssistantViewModel> { parametersOf(1L) })
        assertNotNull(koin.get<MovementEditorViewModel> { parametersOf(1L, null, null) })
        // Lo usa el aviso diario de Android fuera de cualquier pantalla.
        assertNotNull(koin.get<ObserveRemindersUseCase>())
    }
}
