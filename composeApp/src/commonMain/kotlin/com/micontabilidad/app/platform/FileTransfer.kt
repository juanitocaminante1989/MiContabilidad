package com.micontabilidad.app.platform

import androidx.compose.runtime.Composable

/** Guardar y abrir archivos de texto con el selector propio de cada plataforma. */
interface FileTransfer {

    /** Pide al usuario dónde guardar [content]. Devuelve `false` si cancela o falla. */
    suspend fun save(suggestedName: String, content: String): Boolean

    /** Pide al usuario un archivo y devuelve su texto, o `null` si cancela o falla. */
    suspend fun open(): String?
}

@Composable
expect fun rememberFileTransfer(): FileTransfer
