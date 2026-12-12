package com.micontabilidad.assistant.litert

import com.micontabilidad.assistant.di.assistantModule
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.llm.ModelInstaller
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertIs

class LiteRtAssistantModuleTest {

    @Test
    fun liteRtReplacesTheUnavailableEngineWhenLoadedAfterTheAssistantModule() {
        val koin = koinApplication { modules(assistantModule, liteRtAssistantModule) }.koin

        assertIs<LiteRtModelInstaller>(koin.get<ModelInstaller>())
        assertIs<LiteRtLanguageModel>(koin.get<LocalLanguageModel>())
    }
}
