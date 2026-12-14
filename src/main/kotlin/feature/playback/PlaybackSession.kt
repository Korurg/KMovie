package com.github.korurg.feature.playback

import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.feature.playback.domain.VlcStatus
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private val logger = KotlinLogging.logger {}

/**
 * One running player: a child VLC process and the tracking of its playhead.
 *
 * The process is owned here, not by the caller, so it can always be shut down — on a
 * new Watch, when the film ends, and on application exit. Nothing here touches the
 * database: the playhead is handed to [storage], which keeps it testable.
 */
class PlaybackSession(
    private val launch: VlcLaunch,
    private val process: Process,
    initial: Playhead,
    private val storage: suspend (Playhead) -> Unit,
    private val statusOf: suspend () -> VlcStatus? = {
        VlcStatusReader.read(launch.statusUrl(), launch.httpPassword)
    },
    private val pollIntervalMs: Long = PlaybackTiming.POLL_INTERVAL_MS,
    private val persistEveryMs: Long = PlaybackTiming.PERSIST_INTERVAL_MS,
    private val maxFailures: Int = PlaybackTiming.MAX_FAILURES,
    /**
     * The audio track passed at launch, 0-based among audio streams.
     *
     * The HTTP interface never names the playing stream, so the launch choice
     * is the anchor the later decoded-mark guesses are read against.
     */
    private val initialAudioTrackIndex: Int? = null,
    /**
     * Handed the audio stream whenever the selection changes.
     *
     * The choice is recorded as it happens, not at the end ("adaptive choice
     * changed mid-session"), so cancelling the session loses nothing.
     */
    private val audioStorage: suspend (VlcAudioStream?) -> Unit = { _ -> },
) {
    /** Latest known playhead; safe to read from another thread. */
    @Volatile
    var playhead: Playhead = initial
        private set

    /** Latest known audio streams; safe to read from another thread. */
    @Volatile
    var audioStreams: List<VlcAudioStream> = emptyList()
        private set

    /** The stream believed to be playing; safe to read from another thread. */
    @Volatile
    var selectedAudio: VlcAudioStream? = null
        private set

    val isRunning: Boolean get() = process.isAlive

    /**
     * Follows the playhead until the player exits, tracking gives up, or [scope] is
     * cancelled. The last state is always handed to [storage], even on cancellation:
     * that is what makes closing the application lose nothing.
     */
    suspend fun track(scope: CoroutineScope) {
        var failures = 0
        var lastPersistedAt = 0L
        var previousStreams: List<VlcAudioStream> = emptyList()

        while (process.isAlive && scope.isActive) {
            delay(pollIntervalMs)
            val status = statusOf()
            if (status == null) {
                // The interface is slow to bind at start and gone at exit; a run of
                // failures ends tracking, but the player itself is left alone.
                if (++failures >= maxFailures) {
                    logger.info { "vlc: status interface stopped answering, tracking ends" }
                    break
                }
                continue
            }
            failures = 0
            playhead = nextPlayhead(playhead, status)
            audioStreams = status.audioStreams
            val nextAudio = nextAudioSelection(previousStreams, selectedAudio, status, initialAudioTrackIndex)
            previousStreams = status.audioStreams
            if (nextAudio != selectedAudio) {
                selectedAudio = nextAudio
                if (nextAudio != null) recordAudio(nextAudio)
            }
            if (System.currentTimeMillis() - lastPersistedAt >= persistEveryMs) {
                store()
                lastPersistedAt = System.currentTimeMillis()
            }
        }
        // A read right at the end still knows the position a user saw a moment ago.
        if (failures == 0 && process.isAlive) {
            statusOf()?.let { playhead = nextPlayhead(playhead, it) }
        }
        withContext(NonCancellable) { store() }
        logger.info { "vlc: session ended at ${playhead.position}s (finished=${playhead.finished})" }
    }

    /** Writes the current playhead through [storage]; failures never break playback. */
    suspend fun store() {
        runCatching { storage(playhead) }
            .onFailure { logger.warn(it) { "database: cannot save watch position" } }
    }

    /** Hands one audio selection to [audioStorage]; failures never break playback. */
    private suspend fun recordAudio(stream: VlcAudioStream) {
        runCatching { audioStorage(stream) }
            .onFailure { logger.warn(it) { "database: cannot save chosen dubbing" } }
    }

    /**
     * Shuts the player down: SIGTERM first, so VLC flushes its own state, then a hard
     * kill if it ignores the signal. Safe to call more than once.
     */
    fun stop() {
        if (!process.isAlive) return
        logger.info { "vlc: stopping the player" }
        process.destroy()
        runCatching {
            if (!process.waitFor(PlaybackTiming.STOP_GRACE_SECONDS, TimeUnit.SECONDS)) {
                logger.warn { "vlc: player ignored SIGTERM, killing it" }
                process.destroyForcibly()
            }
        }.onFailure { logger.debug(it) { "vlc: cannot wait for the player to exit" } }
    }
}
