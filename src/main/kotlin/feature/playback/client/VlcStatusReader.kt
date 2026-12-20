package com.github.korurg.feature.playback.client

import com.github.korurg.feature.playback.domain.VlcStatus
import com.github.korurg.feature.playback.domain.parseVlcStatus
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.Base64

private val logger = KotlinLogging.logger {}

/**
 * Reads the playhead out of VLC's own HTTP interface.
 *
 * The interface is protected with a password that [VlcCommandBuilder] generates per
 * launch, and the user name is empty: that is the scheme VLC accepts.
 */
object VlcStatusReader {

    suspend fun read(url: String, password: String, ioDispatcher: CoroutineDispatcher = Dispatchers.IO): VlcStatus? =
        withContext(ioDispatcher) {
            val body = runInterruptible {
                runCatching {
                    val connection = URI(url).toURL().openConnection().apply {
                        connectTimeout = 2_000
                        readTimeout = 2_000
                        setRequestProperty(
                            "Authorization",
                            "Basic " + Base64.getEncoder().encodeToString(":$password".toByteArray()),
                        )
                    }
                    connection.getInputStream().bufferedReader().use { it.readText() }
                }.onFailure { logger.debug(it) { "vlc: status read failed" } }.getOrNull()
            }
            body?.let { parseVlcStatus(it) }
        }
}
