package com.github.korurg.unit.feature.update.client

import com.github.korurg.feature.update.client.UpdatePackageDownloader
import com.github.korurg.feature.update.domain.AppVersion
import com.github.korurg.feature.update.domain.AvailableRelease
import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.feature.update.exception.UpdateChecksumException
import com.github.korurg.feature.update.exception.UpdateException
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import kotlinx.coroutines.runBlocking
import java.net.InetSocketAddress
import java.nio.file.Files
import java.security.MessageDigest
import java.util.HexFormat
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val JAR_NAME = "kmovie-1.2.3.jar"

class UpdatePackageDownloaderTest {

    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    private val client = HttpClient(OkHttp) { expectSuccess = true }
    private val downloader = UpdatePackageDownloader(client)
    private val directory = Files.createTempDirectory("kmovie-update-download")
    private val payload = ByteArray(200 * 1024) { index -> (index % 251).toByte() }
    private val release = AvailableRelease(
        version = checkNotNull(AppVersion.parse("1.2.3")),
        jarUrl = "${baseUrl()}/$JAR_NAME",
        checksumsUrl = "${baseUrl()}/SHA256SUMS",
    )

    @AfterTest
    fun cleanUp() {
        client.close()
        server.stop(0)
        directory.toFile().deleteRecursively()
    }

    private fun baseUrl(): String = "http://127.0.0.1:${server.address.port}"

    private fun startServer(checksums: String, jarBytes: ByteArray = payload, jarStatus: Int = 200) {
        server.createContext("/SHA256SUMS") { exchange ->
            respond(exchange, 200, checksums.toByteArray(), "text/plain")
        }
        server.createContext("/$JAR_NAME") { exchange ->
            if (jarStatus == 200) {
                respond(exchange, 200, jarBytes, "application/java-archive")
            } else {
                respond(exchange, jarStatus, "not found".toByteArray(), "text/plain")
            }
        }
        server.start()
    }

    private fun respond(exchange: HttpExchange, status: Int, bytes: ByteArray, contentType: String) {
        exchange.responseHeaders.add("Content-Type", contentType)
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private fun sha256(bytes: ByteArray): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    private fun checksumLine(hash: String = sha256(payload)): String = "$hash  $JAR_NAME\n"

    @Test
    fun `downloads the JAR with progress into a verified part file`() = runBlocking {
        startServer(checksumLine())
        val progress = mutableListOf<DownloadProgress>()

        val part = downloader.download(release, directory) { progress += it }

        assertEquals(directory.resolve("$JAR_NAME.part"), part)
        assertTrue(Files.exists(part))
        assertContentEquals(payload, Files.readAllBytes(part))
        assertFalse(Files.exists(directory.resolve(JAR_NAME)))
        assertEquals(DownloadProgress(0, payload.size.toLong()), progress.first())
        assertEquals(DownloadProgress(payload.size.toLong(), payload.size.toLong()), progress.last())
        assertTrue(progress.size > 2, "expected incremental progress, got ${progress.size} events")
        val nondecreasing = progress.zipWithNext().all { (first, second) ->
            second.downloadedBytes >= first.downloadedBytes
        }
        assertTrue(nondecreasing)
    }

    @Test
    fun `a SHA-256 mismatch removes the part file`() = runBlocking {
        startServer(checksumLine(hash = "0".repeat(64)))
        val part = directory.resolve("$JAR_NAME.part")

        assertFailsWith<UpdateChecksumException> { downloader.download(release, directory) }

        assertFalse(Files.exists(part))
    }

    @Test
    fun `an HTTP error removes a leftover part file`() = runBlocking {
        val part = directory.resolve("$JAR_NAME.part")
        Files.writeString(part, "leftover")
        startServer(checksumLine(), jarStatus = 404)

        assertFailsWith<UpdateException> { downloader.download(release, directory) }

        assertFalse(Files.exists(part))
    }

    @Test
    fun `a leftover part file is overwritten by a new download`() = runBlocking {
        val part = directory.resolve("$JAR_NAME.part")
        Files.writeString(part, "old download")
        startServer(checksumLine())

        val result = downloader.download(release, directory)

        assertEquals(part, result)
        assertContentEquals(payload, Files.readAllBytes(part))
    }
}
