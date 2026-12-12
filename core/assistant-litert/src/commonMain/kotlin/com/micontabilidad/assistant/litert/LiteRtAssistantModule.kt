package com.micontabilidad.assistant.litert

import org.koin.core.module.Module

/**
 * Registra el motor LiteRT-LM y la descarga de Gemma 4 E2B como `LocalLanguageModel` y `ModelInstaller`.
 * Debe cargarse después de `assistantModule` para sustituir a `UnavailableLanguageModel`.
 */
expect val liteRtAssistantModule: Module
