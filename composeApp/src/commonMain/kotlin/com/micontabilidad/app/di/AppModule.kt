package com.micontabilidad.app.di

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
}

val presentationModule = module {
    viewModelOf(::MonthViewModel)
    viewModelOf(::CategoriesViewModel)
    viewModelOf(::StatsViewModel)
    viewModelOf(::TransferViewModel)
    viewModelOf(::AssistantViewModel)
    viewModel { params ->
        MovementEditorViewModel(
            movementId = params.values.getOrNull(0) as Long?,
            initialDate = params.values.getOrNull(1) as LocalDate?,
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
