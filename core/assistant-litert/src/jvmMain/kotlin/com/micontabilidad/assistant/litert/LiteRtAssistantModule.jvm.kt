package com.micontabilidad.assistant.litert

import com.google.ai.edge.litertlm.Backend
import com.micontabilidad.assistant.llm.LocalLanguageModel
import com.micontabilidad.assistant.llm.ModelInstaller
import com.micontabilidad.assistant.model.UnavailableReason
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File
import java.lang.management.ManagementFactory

private val appDirectory = File(System.getProperty("user.home"), ".micontabilidad")

actual val liteRtAssistantModule: Module = module {
    single<DeviceCapabilities> { DesktopDeviceCapabilities() }
    single { LiteRtModelInstaller(LiteRtModelFile.GEMMA_4_E2B, File(appDirectory, "models"), get()) }
    single {
        val installer = get<LiteRtModelInstaller>()
        LiteRtLanguageModel(
            installer = installer,
            modelFile = { installer.modelFile },
            backends = listOf({ Backend.CPU() }),
            cacheDir = File(appDirectory, "cache"),
        )
    }
    single<ModelInstaller> { get<LiteRtModelInstaller>() }
    single<LocalLanguageModel> { get<LiteRtLanguageModel>() }
}

/** LiteRT-LM trae librerías para Linux (x86_64, arm64), macOS (arm64) y Windows (x86_64). */
internal class DesktopDeviceCapabilities(
    private val osName: String = System.getProperty("os.name").orEmpty().lowercase(),
    private val arch: String = System.getProperty("os.arch").orEmpty().lowercase(),
    private val totalMemoryBytes: Long = physicalMemory(),
) : DeviceCapabilities {

    override fun unsupportedReason(): UnavailableReason? {
        val x64 = arch == "amd64" || arch == "x86_64"
        val arm64 = arch == "aarch64" || arch == "arm64"
        val supported = when {
            osName.startsWith("linux") -> x64 || arm64
            osName.startsWith("mac") -> arm64
            osName.startsWith("windows") -> x64
            else -> false
        }
        if (!supported) return UnavailableReason.UNSUPPORTED_DEVICE
        return if (totalMemoryBytes in 1 until MIN_TOTAL_RAM_BYTES) UnavailableReason.UNSUPPORTED_DEVICE else null
    }

    /** En escritorio no se distingue la red con límite de datos. */
    override fun isOnMeteredNetwork(): Boolean = false

    private companion object {
        const val MIN_TOTAL_RAM_BYTES = 6_000_000_000L
    }
}

private fun physicalMemory(): Long =
    (ManagementFactory.getOperatingSystemMXBean() as? com.sun.management.OperatingSystemMXBean)
        ?.totalMemorySize ?: 0L
