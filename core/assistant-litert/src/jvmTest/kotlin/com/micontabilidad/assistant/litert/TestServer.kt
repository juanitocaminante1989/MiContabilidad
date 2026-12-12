package com.micontabilidad.assistant.litert

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.security.MessageDigest

/** Servidor HTTP local que sirve [body] y admite peticiones Range, como el CDN real. */
class TestServer(private val body: ByteArray, private val supportsRange: Boolean = true) : AutoCloseable {
    val requestedRanges = mutableListOf<String?>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/model") { exchange ->
            val range = exchange.requestHeaders.getFirst("Range")
            requestedRanges += range
            val start = range?.takeIf { supportsRange }?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
            val slice = body.copyOfRange(start, body.size)
            exchange.sendResponseHeaders(if (start > 0) 206 else 200, slice.size.toLong())
            exchange.responseBody.use { it.write(slice) }
        }
        start()
    }

    val url: String get() = "http://127.0.0.1:${server.address.port}/model"

    override fun close() = server.stop(0)
}

fun ByteArray.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(this).joinToString("") { "%02x".format(it) }

fun testBytes(size: Int = 3_000_000) = ByteArray(size) { (it % 251).toByte() }
