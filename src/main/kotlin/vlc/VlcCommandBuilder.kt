package com.github.korurg.vlc

import com.github.korurg.vlc.domain.VlcLaunch
import java.net.ServerSocket
import java.util.UUID

/**
 * Builds the command line for one playback session.
 *
 * The HTTP interface is not decoration: it is the only way to read the playhead
 * back from VLC, so every launch gets its own port and password.
 *
 * [startSeconds] is applied with `--start-time`: VLC converts it into a HTTP Range
 * request itself (docs/torrserver.md, 5.2) — TorrServer has no `?t=` parameter.
 */
class VlcCommandBuilder(
    private val portProvider: () -> Int = ::freePort,
    private val passwordProvider: () -> String = { UUID.randomUUID().toString() },
) {

    fun build(executable: String, playUrl: String, startSeconds: Int = 0): VlcLaunch {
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
            add(playUrl)
        }
        return VlcLaunch(command, port, password)
    }

    companion object {
        /** An ephemeral port bound and released right away, just as a hint for VLC. */
        fun freePort(): Int = runCatching {
            ServerSocket(0).use { it.localPort }
        }.getOrDefault(8080)
    }
}
