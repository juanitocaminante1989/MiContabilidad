package com.micontabilidad.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
actual fun rememberFileTransfer(): FileTransfer = remember { UnsupportedFileTransfer }

/**
 * Pendiente en iOS: requiere UIDocumentPicker y solo se puede compilar y probar en un Mac.
 * Mientras tanto, guardar y abrir no hacen nada (la app muestra que la operación no se ha completado).
 */
private object UnsupportedFileTransfer : FileTransfer {
    override suspend fun save(suggestedName: String, content: String): Boolean = false
    override suspend fun open(): String? = null
}
