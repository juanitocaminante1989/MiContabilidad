package com.micontabilidad.assistant.litert

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Error de descarga; [retryable] indica si tiene sentido reintentar (red, servidor). */
class ModelDownloadException(message: String, val retryable: Boolean = true) : Exception(message)

/**
 * Descarga un archivo grande a disco. Escribe en `<destino>.part` y retoma desde ahí si se cortó
 * (cabecera Range). Comprueba tamaño y SHA-256 antes de renombrarlo al destino final, así que el
 * archivo final siempre está completo.
 */
class ModelDownloader(
    private val openConnection: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) {
    suspend fun download(
        url: String,
        target: File,
        expectedSize: Long,
        expectedSha256: String,
        onProgress: (downloadedBytes: Long) -> Unit = {},
    ) = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        val part = File(target.path + PART_SUFFIX)
        if (part.length() > expectedSize) part.delete()
        val digest = MessageDigest.getInstance("SHA-256")
        var downloaded = part.digestInto(digest)
        onProgress(downloaded)

        if (downloaded < expectedSize) {
            val connection = openConnection(URL(url)).apply {
                instanceFollowRedirects = true
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                if (downloaded > 0) setRequestProperty("Range", "bytes=$downloaded-")
            }
            try {
                val append = when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_PARTIAL -> true
                    HttpURLConnection.HTTP_OK -> false
                    else -> throw ModelDownloadException("Respuesta HTTP $code", retryable = code >= 500)
                }
                if (!append && downloaded > 0) {
                    // El servidor no admite retomar: se empieza de cero.
                    digest.reset()
                    downloaded = 0
                }
                connection.inputStream.use { input ->
                    FileOutputStream(part, append).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded)
                        }
                    }
                }
            } finally {
                connection.disconnect()
            }
        }

        if (downloaded != expectedSize) {
            throw ModelDownloadException("Descarga incompleta: $downloaded de $expectedSize bytes")
        }
        if (digest.digest().toHex() != expectedSha256.lowercase()) {
            part.delete()
            throw ModelDownloadException("El archivo descargado no coincide con el esperado")
        }
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) throw ModelDownloadException("No se pudo guardar el modelo", retryable = false)
    }

    /** Añade al hash lo ya descargado y devuelve cuántos bytes hay. */
    private fun File.digestInto(digest: MessageDigest): Long {
        if (!exists()) return 0
        inputStream().use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return length()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    companion object {
        const val PART_SUFFIX = ".part"
        private const val BUFFER_SIZE = 1 shl 20
        private const val TIMEOUT_MS = 30_000
    }
}
