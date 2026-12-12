package com.micontabilidad.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

@Composable
actual fun rememberFileTransfer(): FileTransfer = remember { DesktopFileTransfer }

/** Selector de archivos nativo de AWT. */
private object DesktopFileTransfer : FileTransfer {

    override suspend fun save(suggestedName: String, content: String): Boolean {
        val file = choose(FileDialog.SAVE, suggestedName) ?: return false
        return runCatching { withContext(Dispatchers.IO) { file.writeText(content) } }.isSuccess
    }

    override suspend fun open(): String? {
        val file = choose(FileDialog.LOAD, null) ?: return null
        return runCatching { withContext(Dispatchers.IO) { file.readText() } }.getOrNull()
    }

    private fun choose(mode: Int, name: String?): File? {
        val dialog = FileDialog(null as Frame?, name ?: "", mode)
        name?.let { dialog.file = it }
        dialog.isVisible = true
        val file = dialog.file ?: return null
        return File(dialog.directory, file)
    }
}
