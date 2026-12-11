package com.micontabilidad.app

import androidx.compose.ui.window.ComposeUIViewController
import com.micontabilidad.app.di.initKoin

/** Llamar una sola vez al arrancar la app iOS (en el `init` de la App de SwiftUI). */
fun initKoinIos() {
    initKoin()
}

/** Punto de entrada de la UI para iOS: se muestra desde SwiftUI con `UIViewControllerRepresentable`. */
@Suppress("FunctionName", "unused")
fun MainViewController() = ComposeUIViewController { App() }
