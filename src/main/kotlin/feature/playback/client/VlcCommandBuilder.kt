package com.github.korurg.feature.playback.client

import com.github.korurg.feature.playback.domain.VlcLaunch
import io.github.oshai.kotlinlogging.KotlinLogging
import java.net.ServerSocket
import java.util.UUID

private val logger = KotlinLogging.logger {}

/**
 * Builds the command line for one playback session.
 *
 * The HTTP interface is not decoration: it is the only way to read the playhead
 * back from VLC, so every launch gets its own port and password.
 *
 * [startSeconds] is applied with `--start-time`: VLC converts it into a HTTP Range
 * request itself (раздел «VLC умеет сам» в docs/torrserver.md) — TorrServer has no `?t=` parameter.
 *
 * [audioTrackIndex] is passed as `--audio-track`: VLC counts audio streams
 * only, 0-based, so the picker's probe order and the player's numbering agree.
 */
class VlcCommandBuilder(
    private val portProvider: () -> Int = ::freePort,
    private val passwordProvider: () -> String = { UUID.randomUUID().toString() },
) {

    fun build(executable: String, playUrl: String, startSeconds: Int = 0, audioTrackIndex: Int? = null): VlcLaunch {
        val port = portProvider()
        val password = passwordProvider()
        val command = buildList {
            add(executable)
            // The HTTP interface must be first on the extraints list, and VLC
            // refuses to expose it without a password.
            add("--extraintf=http")
            add("--http-host=127.0.0.1")
            add("--http-port=$port")
            add("--http-password=$password")
            // A user `vlcrc` with one-instance would hand our URL to an existing
            // window, and the process we track would exit immediately.
            add("--no-one-instance")
            // Keep the window in front: the app itself stays behind it.
            add("--no-video-title-show")
            if (startSeconds > 0) add("--start-time=$startSeconds")
            // `--audio-track` counts audio streams only, 0-based: the same order
            // the probe lists them in and the picker hands over.
            if (audioTrackIndex != null && audioTrackIndex >= 0) add("--audio-track=$audioTrackIndex")
            add(playUrl)
        }
        return VlcLaunch(command, port, password)
    }

    companion object {
        private const val FALLBACK_PORT = 8080

        /** An ephemeral port bound and released right away, just as a hint for VLC. */
        fun freePort(): Int = runCatching {
            ServerSocket(0).use { it.localPort }
        }.onFailure { logger.warn(it) { "vlc: cannot pick a free port, using $FALLBACK_PORT" } }
            .getOrDefault(FALLBACK_PORT)
    }
}
