package com.micontabilidad.app.platform

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

@Composable
actual fun rememberFileTransfer(): FileTransfer {
    val context = LocalContext.current
    val transfer = remember(context) { AndroidFileTransfer(context.contentResolver) }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        transfer.deliver(it)
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        transfer.deliver(it)
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { transfer.deliver(it) }
    transfer.launchers = Launchers(
        save = { name -> if (name.endsWith(".csv")) saveCsv.launch(name) else saveJson.launch(name) },
        open = { open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
    )
    return transfer
}

private class Launchers(val save: (String) -> Unit, val open: () -> Unit)

/** Usa el Storage Access Framework: el usuario elige el documento y la app solo lee o escribe en él. */
private class AndroidFileTransfer(private val resolver: android.content.ContentResolver) : FileTransfer {

    var launchers: Launchers? = null
    private var pending: CancellableContinuation<Uri?>? = null

    fun deliver(uri: Uri?) {
        pending?.resume(uri)
        pending = null
    }

    private suspend fun pick(launch: (Launchers) -> Unit): Uri? = suspendCancellableCoroutine { continuation ->
        val current = launchers
        if (current == null) {
            continuation.resume(null)
            return@suspendCancellableCoroutine
        }
        pending = continuation
        continuation.invokeOnCancellation { pending = null }
        launch(current)
    }

    override suspend fun save(suggestedName: String, content: String): Boolean {
        val uri = pick { it.save(suggestedName) } ?: return false
        return runCatching {
            withContext(Dispatchers.IO) {
                resolver.openOutputStream(uri, "wt")!!.use { it.write(content.toByteArray(Charsets.UTF_8)) }
            }
        }.isSuccess
    }

    override suspend fun open(): String? {
        val uri = pick { it.open() } ?: return null
        return runCatching {
            withContext(Dispatchers.IO) {
                resolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }
            }
        }.getOrNull()
    }
}
