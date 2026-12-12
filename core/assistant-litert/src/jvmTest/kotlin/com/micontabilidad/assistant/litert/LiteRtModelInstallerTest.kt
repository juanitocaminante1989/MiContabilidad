package com.micontabilidad.assistant.litert

import com.micontabilidad.assistant.model.AssistantError
import com.micontabilidad.assistant.model.AssistantException
import com.micontabilidad.assistant.model.ModelAvailability
import com.micontabilidad.assistant.model.UnavailableReason
import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LiteRtModelInstallerTest {

    private val dir: File = Files.createTempDirectory("modelos").toFile()
    private val body = testBytes(500_000)

    private class Capabilities(
        val reason: UnavailableReason? = null,
        val metered: Boolean = false,
    ) : DeviceCapabilities {
        override fun unsupportedReason() = reason
        override fun isOnMeteredNetwork() = metered
    }

    private fun model(url: String = "http://127.0.0.1:1/no", sha: String = body.sha256()) =
        LiteRtModelFile("modelo.litertlm", url, body.size.toLong(), sha)

    @Test
    fun unsupportedDeviceIsUnavailable() {
        val installer = LiteRtModelInstaller(model(), dir, Capabilities(reason = UnavailableReason.UNSUPPORTED_DEVICE))

        assertEquals(ModelAvailability.Unavailable(UnavailableReason.UNSUPPORTED_DEVICE), installer.availability.value)
    }

    @Test
    fun existingCompleteModelIsReady() {
        File(dir, "modelo.litertlm").writeBytes(body)

        assertEquals(ModelAvailability.Ready, LiteRtModelInstaller(model(), dir, Capabilities()).availability.value)
    }

    @Test
    fun incompleteModelMustBeDownloaded() {
        File(dir, "modelo.litertlm").writeBytes(body.copyOfRange(0, 10))

        assertEquals(
            ModelAvailability.Downloadable(body.size.toLong()),
            LiteRtModelInstaller(model(), dir, Capabilities()).availability.value,
        )
    }

    @Test
    fun meteredNetworkBlocksTheDownload() = runTest {
        val installer = LiteRtModelInstaller(model(), dir, Capabilities(metered = true))

        val error = assertFailsWith<AssistantException> { installer.install() }

        assertEquals(AssistantError.METERED_NETWORK, error.error)
        assertEquals(ModelAvailability.Downloadable(body.size.toLong()), installer.availability.value)
    }

    @Test
    fun installDownloadsAndBecomesReady() = runTest {
        TestServer(body).use { server ->
            val installer = LiteRtModelInstaller(model(server.url), dir, Capabilities())

            installer.install()

            assertEquals(ModelAvailability.Ready, installer.availability.value)
            assertEquals(body.size.toLong(), installer.modelFile.length())
        }
    }

    @Test
    fun failedDownloadCanBeRetried() = runTest {
        TestServer(body).use { server ->
            val installer = LiteRtModelInstaller(model(server.url, sha = "0".repeat(64)), dir, Capabilities())

            val error = assertFailsWith<AssistantException> { installer.install() }

            assertEquals(AssistantError.DOWNLOAD_FAILED, error.error)
            assertEquals(ModelAvailability.Downloadable(body.size.toLong()), installer.availability.value)
        }
    }
}
