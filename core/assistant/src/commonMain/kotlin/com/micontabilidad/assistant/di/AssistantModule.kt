package com.micontabilidad.assistant.di

import com.micontabilidad.assistant.conversation.AskAssistantUseCase
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.llm.UnavailableLanguageModel
import com.micontabilidad.assistant.proposal.ApplyProposalUseCase
import com.micontabilidad.assistant.proposal.UndoAppliedProposalUseCase
import com.micontabilidad.assistant.tool.CategoriesTool
import com.micontabilidad.assistant.tool.ForecastTool
import com.micontabilidad.assistant.tool.MonthSummaryTool
import com.micontabilidad.assistant.tool.ProposeMovementEditTool
import com.micontabilidad.assistant.tool.ProposeNewMovementTool
import com.micontabilidad.assistant.tool.SearchMovementsTool
import com.micontabilidad.assistant.tool.ToolRegistry
import com.micontabilidad.assistant.tool.ToolRegistryFactory
import com.micontabilidad.assistant.tool.YearSummaryTool
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module

/**
 * Asistente. Necesita los casos de uso del dominio registrados en otro módulo. Mientras no haya motor
 * de inferencia, el modelo es [UnavailableLanguageModel]; cada plataforma podrá sustituirlo cargando
 * después un módulo que registre su [LocalLanguageModel] y su [ModelInstaller].
 */
val assistantModule: Module = module {
    single { UnavailableLanguageModel() }
    single<LocalLanguageModel> { get<UnavailableLanguageModel>() }
    single<ModelInstaller> { get<UnavailableLanguageModel>() }
    factory {
        ToolRegistryFactory { ledgerId ->
            ToolRegistry(
                listOf(
                    MonthSummaryTool(ledgerId, get()),
                    YearSummaryTool(ledgerId, get()),
                    SearchMovementsTool(ledgerId, get()),
                    ForecastTool(ledgerId, get()),
                    CategoriesTool(get()),
                    ProposeNewMovementTool(ledgerId, get(), get()),
                    ProposeMovementEditTool(ledgerId, get(), get(), get()),
                ),
            )
        }
    }
    factoryOf(::AskAssistantUseCase)
    factoryOf(::ApplyProposalUseCase)
    factoryOf(::UndoAppliedProposalUseCase)
}
