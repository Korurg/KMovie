package com.github.korurg.feature.update.client

import com.github.korurg.feature.update.domain.AvailableRelease
import com.github.korurg.feature.update.domain.DownloadProgress
import com.github.korurg.feature.update.domain.Sha256Sums
import com.github.korurg.feature.update.exception.UpdateChecksumException
import com.github.korurg.feature.update.exception.UpdateException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readAvailable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.security.MessageDigest
import java.util.HexFormat

private val logger = KotlinLogging.logger {}

private const val SUCCESS_MIN = 200
private const val SUCCESS_MAX = 299
private const val BUFFER_BYTES = 64 * 1024

/**
 * Downloads a release JAR next to the running one, verifies its SHA-256 and leaves the
 * verified `kmovie-X.Y.Z.jar.part` for the installer.
 *
 * The download overwrites any leftover `.part` from an interrupted attempt and removes
 * it on any failure, so retrying starts clean. Progress is reported on the IO dispatcher.
 */
class UpdatePackageDownloader(
    private val client: HttpClient,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun download(
        release: AvailableRelease,
        targetDirectory: Path,
        onProgress: (DownloadProgress) -> Unit = {},
    ): Path = withContext(ioDispatcher) {
        val jarName = "kmovie-${release.version}.jar"
        val part = targetDirectory.resolve("$jarName.part")
        runCatchingCancellable {
            val expectedHash = expectedChecksum(release.checksumsUrl, jarName)
            val actualHash = downloadJar(release.jarUrl, part, onProgress)
            if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                logger.warn { "update: SHA-256 mismatch for $jarName" }
                throw UpdateChecksumException("SHA-256 mismatch for $jarName")
            }
            part
        }.onFailure { error ->
            deletePart(part)
            if (error !is UpdateException) {
                logger.error(error) { "update: unexpected failure downloading $jarName" }
            }
        }.getOrThrow()
    }

    private suspend fun expectedChecksum(checksumsUrl: String, jarName: String): String {
        val text = fetchChecksums(checksumsUrl)
        val checksums = Sha256Sums.parse(text) ?: failChecksum("Malformed SHA256SUMS")
        return checksums[jarName] ?: failChecksum("SHA256SUMS has no entry for $jarName")
    }

    private suspend fun fetchChecksums(checksumsUrl: String): String = runCatchingCancellable {
        val response = client.get(checksumsUrl)
        if (response.status.value !in SUCCESS_MIN..SUCCESS_MAX) {
            failDownload("SHA256SUMS download failed with HTTP ${response.status.value}")
        }
        response.bodyAsText()
    }.getOrElse { error ->
        if (error is UpdateException) throw error
        failDownload("Cannot download SHA256SUMS", error)
    }

    private suspend fun downloadJar(jarUrl: String, part: Path, onProgress: (DownloadProgress) -> Unit): String =
        runCatchingCancellable {
            client.prepareGet(jarUrl).execute { response ->
                if (response.status.value !in SUCCESS_MIN..SUCCESS_MAX) {
                    failDownload("JAR download failed with HTTP ${response.status.value}")
                }
                val totalBytes = response.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                val channel = response.bodyAsChannel()
                val digest = MessageDigest.getInstance("SHA-256")
                try {
                    writeJar(part, channel, totalBytes, digest, onProgress)
                } finally {
                    channel.cancel(null)
                }
                HexFormat.of().formatHex(digest.digest())
            }
        }.getOrElse { error ->
            if (error is UpdateException) throw error
            failDownload("Cannot download JAR", error)
        }

    private suspend fun writeJar(
        part: Path,
        channel: ByteReadChannel,
        totalBytes: Long?,
        digest: MessageDigest,
        onProgress: (DownloadProgress) -> Unit,
    ) {
        val output = openPart(part)
        output.use { stream ->
            onProgress(DownloadProgress(downloadedBytes = 0, totalBytes = totalBytes))
            val buffer = ByteBuffer.allocate(BUFFER_BYTES)
            var downloaded = 0L
            while (true) {
                buffer.clear()
                val read = channel.readAvailable(buffer)
                if (read <= 0) break
                val bytes = buffer.array()
                writeChunk(stream, part, bytes, read)
                digest.update(bytes, 0, read)
                downloaded += read
                onProgress(DownloadProgress(downloaded, totalBytes))
            }
        }
    }

    private fun openPart(part: Path): OutputStream = try {
        Files.newOutputStream(
            part,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE,
        )
    } catch (e: IOException) {
        logger.error(e) { "update: cannot create $part" }
        throw UpdateException("Cannot create $part", e)
    }

    private fun writeChunk(output: OutputStream, part: Path, bytes: ByteArray, length: Int) {
        try {
            output.write(bytes, 0, length)
        } catch (e: IOException) {
            logger.error(e) { "update: cannot write $part" }
            throw UpdateException("Cannot write $part", e)
        }
    }

    private fun failDownload(message: String, cause: Throwable? = null): Nothing {
        if (cause == null) {
            logger.warn { "update: $message" }
        } else {
            logger.warn(cause) { "update: $message" }
        }
        throw UpdateException(message, cause)
    }

    private fun failChecksum(message: String): Nothing {
        logger.error { "update: $message" }
        throw UpdateChecksumException(message)
    }

    private fun deletePart(part: Path) {
        try {
            Files.deleteIfExists(part)
        } catch (e: IOException) {
            logger.error(e) { "update: cannot delete temporary download $part" }
        }
    }
}
