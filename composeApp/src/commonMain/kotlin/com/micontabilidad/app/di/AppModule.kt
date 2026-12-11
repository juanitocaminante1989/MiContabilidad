package com.micontabilidad.app.di

import com.micontabilidad.app.presentation.editor.MovementEditorViewModel
import com.micontabilidad.app.presentation.month.MonthViewModel
import com.micontabilidad.data.di.dataModule
import com.micontabilidad.domain.time.DateProvider
import com.micontabilidad.domain.time.SystemDateProvider
import com.micontabilidad.domain.usecase.AddCategoryUseCase
import com.micontabilidad.domain.usecase.ChangeAmountFromDateUseCase
import com.micontabilidad.domain.usecase.DeleteMovementUseCase
import com.micontabilidad.domain.usecase.GetMovementUseCase
import com.micontabilidad.domain.usecase.ObserveCategoriesUseCase
import com.micontabilidad.domain.usecase.ObserveMonthSummaryUseCase
import com.micontabilidad.domain.usecase.SaveMovementUseCase
import kotlinx.datetime.LocalDate
import org.koin.core.KoinApplication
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
}

val presentationModule = module {
    viewModelOf(::MonthViewModel)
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
        )
    }
}

val appModules = listOf(dataModule, domainModule, presentationModule)

/** Punto de entrada común de la inyección de dependencias; cada plataforma añade lo suyo en [config]. */
fun initKoin(config: KoinAppDeclaration? = null): KoinApplication = startKoin {
    config?.invoke(this)
    modules(appModules)
}
