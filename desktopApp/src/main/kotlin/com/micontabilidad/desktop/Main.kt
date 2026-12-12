package com.micontabilidad.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.micontabilidad.app.App
import com.micontabilidad.app.di.initKoin
import com.micontabilidad.assistant.litert.liteRtAssistantModule

fun main() {
    initKoin(platformModules = listOf(liteRtAssistantModule))
    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Mi contabilidad",
            state = rememberWindowState(width = 480.dp, height = 860.dp),
        ) {
            App()
        }
    }
}
