package com.github.korurg.feature.playback.client

import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.feature.playback.domain.VlcStatusXml
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64

private val logger = KotlinLogging.logger {}

/**
 * Switches the playing audio stream over VLC's own HTTP interface.
 *
 * The command takes the number from the stream (`Stream N` in the status
 * document, video included), unlike the launch flag which counts audio streams
 * only. It answers the fresh status, which is how a failed switch (the player
 * going away, a stream that does not exist) is told apart from a quiet success.
 */
object VlcTrackSwitcher {

    suspend fun selectAudioTrack(
        launch: VlcLaunch,
        streamIndex: Int,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): Boolean = withContext(ioDispatcher) {
        val target = switchUrl(launch, streamIndex)
        val body = runInterruptible {
            runCatching {
                val connection = URI(target).toURL().openConnection().apply {
                    connectTimeout = 2_000
                    readTimeout = 2_000
                    setRequestProperty(
                        "Authorization",
                        "Basic " + Base64.getEncoder().encodeToString(":${launch.httpPassword}".toByteArray()),
                    )
                }
                connection.getInputStream().bufferedReader().use { it.readText() }
            }.onFailure { logger.debug(it) { "vlc: audio track switch failed" } }.getOrNull()
        }
        body?.let(VlcStatusXml::isStatusResponse) == true
    }

    /** Builds the switch URL for [streamIndex]; exported for tests. */
    fun switchUrl(launch: VlcLaunch, streamIndex: Int): String {
        val value = URLEncoder.encode(streamIndex.toString(), StandardCharsets.UTF_8.name())
        return "${launch.statusUrl()}?command=audio_track&val=$value"
    }
}
