package com.micontabilidad.assistant.litert

import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.ModelAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * Gestiona el archivo del modelo en [directory]: si el dispositivo lo admite, si ya está descargado y
 * su descarga con progreso. El archivo final solo existe tras verificar tamaño y hash, así que al
 * arrancar basta con comprobar que está y que mide lo esperado.
 *
 * La descarga corre en un ámbito propio: si quien llama a [install] se cancela (p. ej. el usuario sale
 * de la pantalla), la descarga sigue mientras la app esté abierta.
 */
class LiteRtModelInstaller(
    private val model: LiteRtModelFile,
    private val directory: File,
    private val capabilities: DeviceCapabilities,
    private val downloader: ModelDownloader = ModelDownloader(),
) : ModelInstaller {

    val modelFile: File get() = File(directory, model.fileName)

    private val state = MutableStateFlow(initialState())
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val availability: StateFlow<ModelAvailability> = state.asStateFlow()

    override suspend fun install() = scope.async { installNow() }.await()

    private suspend fun installNow() = mutex.withLock {
        if (state.value !is ModelAvailability.Downloadable) return@withLock
        if (capabilities.isOnMeteredNetwork()) throw AssistantException(AssistantError.METERED_NETWORK)
        directory.mkdirs()
        val pending = model.sizeBytes - File(modelFile.path + ModelDownloader.PART_SUFFIX).length()
        if (directory.usableSpace < pending + FREE_SPACE_MARGIN_BYTES) {
            throw AssistantException(AssistantError.INSUFFICIENT_STORAGE)
        }
        state.value = ModelAvailability.Downloading(progress = 0f)
        try {
            downloader.download(model.url, modelFile, model.sizeBytes, model.sha256) { bytes ->
                state.value = ModelAvailability.Downloading(bytes.toFloat() / model.sizeBytes)
            }
            state.value = ModelAvailability.Ready
        } catch (e: CancellationException) {
            state.value = ModelAvailability.Downloadable(model.sizeBytes)
            throw e
        } catch (e: ModelDownloadException) {
            state.value = ModelAvailability.Downloadable(model.sizeBytes)
            throw AssistantException(AssistantError.DOWNLOAD_FAILED).apply { initCause(e) }
        } catch (e: java.io.IOException) {
            state.value = ModelAvailability.Downloadable(model.sizeBytes)
            throw AssistantException(AssistantError.DOWNLOAD_FAILED).apply { initCause(e) }
        }
    }

    private fun initialState(): ModelAvailability {
        capabilities.unsupportedReason()?.let { return ModelAvailability.Unavailable(it) }
        return if (modelFile.isFile && modelFile.length() == model.sizeBytes) {
            ModelAvailability.Ready
        } else {
            ModelAvailability.Downloadable(model.sizeBytes)
        }
    }

    private companion object {
        /** Espacio que se deja libre además del modelo, para no llenar el dispositivo. */
        const val FREE_SPACE_MARGIN_BYTES = 500L * 1024 * 1024
    }
}
