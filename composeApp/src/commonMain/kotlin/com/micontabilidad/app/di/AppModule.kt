package com.micontabilidad.app.di

import com.micontabilidad.domain.usecase.SetNotificationsEnabledUseCase
import com.micontabilidad.domain.usecase.SetThemeModeUseCase
import com.micontabilidad.domain.usecase.SetLanguageUseCase
import com.micontabilidad.domain.usecase.ObserveAppSettingsUseCase
import com.micontabilidad.domain.usecase.DeleteLedgerUseCase
import com.micontabilidad.domain.usecase.RenameLedgerUseCase
import com.micontabilidad.domain.usecase.CreateLedgerUseCase
import com.micontabilidad.domain.usecase.ObserveLedgersUseCase
import com.micontabilidad.app.presentation.settings.SettingsViewModel
import com.micontabilidad.app.presentation.ledgers.LedgersViewModel
import com.micontabilidad.app.presentation.assistant.AssistantViewModel
import com.micontabilidad.app.presentation.categories.CategoriesViewModel
import com.micontabilidad.app.presentation.editor.MovementEditorViewModel
import com.micontabilidad.app.presentation.month.MonthViewModel
import com.micontabilidad.app.presentation.stats.StatsViewModel
import com.micontabilidad.app.presentation.transfer.TransferViewModel
import com.micontabilidad.assistant.di.assistantModule
import com.micontabilidad.data.di.dataModule
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.time.SystemDateProvider
import com.micontabilidad.domain.usecase.AddCategoryUseCase
import com.micontabilidad.domain.usecase.DeleteCategoryUseCase
import com.micontabilidad.domain.usecase.UpdateCategoryUseCase
import com.micontabilidad.domain.usecase.StopRecurrenceUseCase
import com.micontabilidad.domain.usecase.SetStartingBalanceUseCase
import com.micontabilidad.domain.usecase.SetBudgetUseCase
import com.micontabilidad.domain.usecase.RemoveBudgetUseCase
import com.micontabilidad.domain.usecase.ObserveYearSummaryUseCase
import com.micontabilidad.domain.usecase.ObserveRemindersUseCase
import com.micontabilidad.domain.usecase.ObserveForecastUseCase
import com.micontabilidad.domain.usecase.ObserveBudgetsUseCase
import com.micontabilidad.domain.usecase.ImportCsvUseCase
import com.micontabilidad.domain.usecase.ImportBackupUseCase
import com.micontabilidad.domain.usecase.ExportCsvUseCase
import com.micontabilidad.domain.usecase.ExportBackupUseCase
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.DeleteMovementUseCase
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import kotlinx.datetime.LocalDate
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.parameter.ParametersHolder
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

val domainModule = module {
    single<DateProvider> { SystemDateProvider() }
    factoryOf(::ObserveMonthSummaryUseCase)
    factoryOf(::GetMovementUseCase)
    factoryOf(::SaveMovementUseCase)
    factoryOf(::ChangeAmountFromDateUseCase)
    factoryOf(::DeleteMovementUseCase)
    factoryOf(::ObserveCategoriesUseCase)
    factoryOf(::AddCategoryUseCase)
    factoryOf(::UpdateCategoryUseCase)
    factoryOf(::DeleteCategoryUseCase)
    factoryOf(::ObserveBudgetsUseCase)
    factoryOf(::SetBudgetUseCase)
    factoryOf(::RemoveBudgetUseCase)
    factoryOf(::ObserveYearSummaryUseCase)
    factoryOf(::ObserveForecastUseCase)
    factoryOf(::SetStartingBalanceUseCase)
    factoryOf(::StopRecurrenceUseCase)
    factoryOf(::ObserveRemindersUseCase)
    factoryOf(::ExportBackupUseCase)
    factoryOf(::ImportBackupUseCase)
    factoryOf(::ExportCsvUseCase)
    factoryOf(::ImportCsvUseCase)
    factoryOf(::ObserveLedgersUseCase)
    factoryOf(::CreateLedgerUseCase)
    factoryOf(::RenameLedgerUseCase)
    factoryOf(::DeleteLedgerUseCase)
    factoryOf(::ObserveAppSettingsUseCase)
    factoryOf(::SetLanguageUseCase)
    factoryOf(::SetThemeModeUseCase)
    factoryOf(::SetNotificationsEnabledUseCase)
}

/** Los ViewModels de una contabilidad reciben su id como primer parámetro. */
val presentationModule = module {
    viewModelOf(::LedgersViewModel)
    viewModelOf(::SettingsViewModel)
    viewModel { params -> MonthViewModel(params.ledgerId(), get(), get(), get(), get(), get()) }
    viewModel { params ->
        CategoriesViewModel(params.ledgerId(), get(), get(), get(), get(), get(), get(), get())
    }
    viewModel { params -> StatsViewModel(params.ledgerId(), get(), get(), get(), get()) }
    viewModel { params -> TransferViewModel(params.ledgerId(), get(), get(), get(), get(), get()) }
    viewModel { params -> AssistantViewModel(params.ledgerId(), get(), get(), get(), get(), get(), get()) }
    viewModel { params ->
        MovementEditorViewModel(
            ledgerId = params.ledgerId(),
            movementId = params.values.getOrNull(1) as Long?,
            initialDate = params.values.getOrNull(2) as LocalDate?,
            dateProvider = get(),
            getMovement = get(),
            observeCategories = get(),
            saveMovement = get(),
            changeAmountFromDate = get(),
            deleteMovement = get(),
            stopRecurrence = get(),
        )
    }
}

private fun ParametersHolder.ledgerId() = values.first() as Long

val appModules = listOf(dataModule, domainModule, assistantModule, presentationModule)

/**
 * Punto de entrada común de la inyección de dependencias; cada plataforma añade lo suyo en [config].
 * [platformModules] se cargan después de los comunes y pueden sustituir sus definiciones
 * (por ejemplo, el motor del asistente).
 */
fun initKoin(platformModules: List<Module> = emptyList(), config: KoinAppDeclaration? = null): KoinApplication =
    startKoin {
        config?.invoke(this)
        modules(appModules + platformModules)
    }
