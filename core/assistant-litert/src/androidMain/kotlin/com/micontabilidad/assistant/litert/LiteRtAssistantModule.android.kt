package com.micontabilidad.assistant.litert

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Build
import com.google.ai.edge.litertlm.Backend
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.model.UnavailableReason
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

actual val liteRtAssistantModule: Module = module {
    single<DeviceCapabilities> { AndroidDeviceCapabilities(androidContext()) }
    single {
        LiteRtModelInstaller(LiteRtModelFile.GEMMA_4_E2B, File(androidContext().filesDir, "models"), get())
    }
    single {
        val installer = get<LiteRtModelInstaller>()
        LiteRtLanguageModel(
            installer = installer,
            modelFile = { installer.modelFile },
            backends = listOf({ Backend.GPU() }, { Backend.CPU() }),
            cacheDir = File(androidContext().cacheDir, "litertlm"),
        )
    }
    single<ModelInstaller> { get<LiteRtModelInstaller>() }
    single<LocalLanguageModel> { get<LiteRtLanguageModel>() }
}

/** Gemma 4 E2B necesita arm64 (o x86_64 en emulador) y unos 6 GB de RAM en total. */
internal class AndroidDeviceCapabilities(private val context: Context) : DeviceCapabilities {

    override fun unsupportedReason(): UnavailableReason? {
        if (Build.SUPPORTED_ABIS.none { it in SUPPORTED_ABIS }) return UnavailableReason.UNSUPPORTED_DEVICE
        val memory = ActivityManager.MemoryInfo()
        context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory)
        return if (memory.totalMem in 1 until MIN_TOTAL_RAM_BYTES) UnavailableReason.UNSUPPORTED_DEVICE else null
    }

    override fun isOnMeteredNetwork(): Boolean =
        context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered ?: true

    private companion object {
        val SUPPORTED_ABIS = setOf("arm64-v8a", "x86_64")

        /** Un móvil de 6 GB informa algo menos de memoria total; se deja margen. */
        const val MIN_TOTAL_RAM_BYTES = 5_500_000_000L
    }
}
