package com.micontabilidad.assistant.litert

import kotlinx.coroutines.test.runTest
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ModelDownloaderTest {

    private val dir: File = Files.createTempDirectory("modelos").toFile()
    private val body = testBytes()

    @Test
    fun downloadsVerifiesAndReportsProgress() = runTest {
        TestServer(body).use { server ->
            val target = File(dir, "modelo.litertlm")
            val progress = mutableListOf<Long>()

            ModelDownloader().download(server.url, target, body.size.toLong(), body.sha256()) { progress += it }

            assertContentEquals(body, target.readBytes())
            assertFalse(File(target.path + ModelDownloader.PART_SUFFIX).exists())
            assertEquals(body.size.toLong(), progress.last())
        }
    }

    @Test
    fun resumesFromPartialFile() = runTest {
        TestServer(body).use { server ->
            val target = File(dir, "modelo.litertlm")
            File(target.path + ModelDownloader.PART_SUFFIX).writeBytes(body.copyOfRange(0, 1_000_000))

            ModelDownloader().download(server.url, target, body.size.toLong(), body.sha256())

            assertEquals(listOf<String?>("bytes=1000000-"), server.requestedRanges)
            assertContentEquals(body, target.readBytes())
        }
    }

    @Test
    fun restartsWhenServerIgnoresRange() = runTest {
        TestServer(body, supportsRange = false).use { server ->
            val target = File(dir, "modelo.litertlm")
            File(target.path + ModelDownloader.PART_SUFFIX).writeBytes(body.copyOfRange(0, 1_000_000))

            ModelDownloader().download(server.url, target, body.size.toLong(), body.sha256())

            assertContentEquals(body, target.readBytes())
        }
    }

    @Test
    fun corruptedDownloadIsDiscarded() = runTest {
        TestServer(body).use { server ->
            val target = File(dir, "modelo.litertlm")

            assertFailsWith<ModelDownloadException> {
                ModelDownloader().download(server.url, target, body.size.toLong(), "0".repeat(64))
            }

            assertFalse(target.exists())
            assertFalse(File(target.path + ModelDownloader.PART_SUFFIX).exists())
        }
    }

    @Test
    fun wrongSizeFails() = runTest {
        TestServer(body).use { server ->
            val target = File(dir, "modelo.litertlm")

            val error = assertFailsWith<ModelDownloadException> {
                ModelDownloader().download(server.url, target, body.size + 10L, body.sha256())
            }

            assertTrue(error.message!!.contains("incompleta"))
            assertFalse(target.exists())
        }
    }
}
