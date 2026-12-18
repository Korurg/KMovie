package com.github.korurg.feature.playback

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.torrserver.client.TorrServerClient
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.ui.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicReference

private val logger = KotlinLogging.logger {}

/**
 * Plays a TorrServer file through VLC and remembers where the user stopped.
 *
 * Four things happen per session:
 * 1. the torrent is made playable — `/play` answers 500 for a torrent the server has
 *    unloaded, so a dropped hash is re-added from the library before VLC starts;
 * 2. resume position is read from the database and passed as `--start-time`;
 * 3. while VLC runs, its own HTTP interface reports the playhead, which is written
 *    back to the database;
 * 4. the remembered dubbing is passed as `--audio-track` when its index is known
 *    for this file, or applied over the HTTP interface once the stream list is
 *    known, and whatever stream plays is remembered for the file and the title.
 *
 * VLC is a child of this application: one session is alive at a time, and it is
 * terminated when the application exits ([terminate]). Closing the window closes the
 * player, the same way it closes the TorrServer container.
 */
class PlaybackService(
    internal val client: TorrServerClient,
    internal val progress: WatchProgressRepository,
    private val scope: CoroutineScope,
    internal val hooks: PlaybackHooks,
    internal val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _notices = MutableStateFlow<MessageKey?>(null)

    /** Last user-visible outcome, consumed by the screen that started playback. */
    val notices: StateFlow<MessageKey?> = _notices.asStateFlow()

    private val _active = MutableStateFlow<PlaybackRequest?>(null)

    /** The session currently tracked, `null` when no VLC was started by kmovie. */
    val active: StateFlow<PlaybackRequest?> = _active.asStateFlow()

    private var tracking: Job? = null

    /** One-shot application of a preferred studio that had no track index at launch. */
    private var audioApply: Job? = null

    /**
     * The running player. An atomic reference, not a coroutine-local value: [terminate]
     * runs from a shutdown hook, on another thread, and must see it.
     */
    internal val session = AtomicReference<PlaybackSession?>(null)

    @Volatile
    private var terminated = false

    fun consumeNotice(): MessageKey? {
        val current = _notices.value
        _notices.value = null
        return current
    }

    internal fun notice(key: MessageKey) {
        _notices.value = key
    }

    /**
     * Opens [request] in a new VLC window. Returns immediately: the process and the
     * tracking loop live in the service scope, so switching screens does not stop
     * playback.
     */
    fun play(request: PlaybackRequest) {
        val executable = hooks.executableProvider().trim()
        if (executable.isEmpty()) {
            logger.warn { "vlc: executable is not configured" }
            notice(MessageKey.VLC_NOT_CONFIGURED)
            return
        }
        // One player at a time: the new session starts only after the previous one has
        // fully finished storing and stopping. Cancelling without joining let the old
        // session's cleanup run against the new session's state.
        val previous = tracking
        tracking = scope.launch {
            previous?.cancelAndJoin()
            stopCurrent()
            if (terminated) return@launch
            runSession(request, executable)
        }
    }

    /**
     * Stops the player and tracking. Called on application exit, so VLC never
     * outlives the window it was started from.
     *
     * The position is written here, before the player goes away: cancelling the
     * tracking coroutine could otherwise drop the last few seconds of the session.
     * This is the one place `runBlocking` is allowed: the process is exiting and there
     * is no scope left to write into.
     */
    fun terminate() {
        terminated = true
        tracking?.cancel()
        audioApply?.cancel()
        audioApply = null
        tracking = null
        val running = session.getAndSet(null)
        if (running != null) {
            runCatching {
                runBlocking { running.store() }
            }.onFailure { logger.error(it) { "database: cannot save watch position on exit" } }
            running.stop()
        }
    }

    /**
     * Saves and stops the current session without blocking the caller.
     *
     * This runs on the IO dispatcher inside the play transition: the caller is a
     * click on a Compose screen, and a blocking SQLite write there stalls the UI thread
     * for as long as the database takes.
     */
    private suspend fun stopCurrent() {
        val running = session.getAndSet(null) ?: return
        withContext(ioDispatcher) {
            runCatchingCancellable { running.store() }
                .onFailure { cause -> logger.error(cause) { "database: cannot save watch position" } }
        }
        running.stop()
    }

    private suspend fun runSession(request: PlaybackRequest, executable: String) {
        if (terminated) return
        val hash = request.torrentHash.lowercase()
        val resumed = loadResume(hash, request)
        val file = resolvePlayableFile(request, hash) ?: return
        val episodeId = hooks.episodeResolver(request)
        val titleId = resolveTitleId(request)
        val preferred = preferredAudio(request, resumed, titleId)
        markWatched(hash, request, file, episodeId, preferred)
        // Clicking a watched episode is an explicit replay from zero; otherwise resume
        // the stored playhead (even a finished file resumes its last minutes).
        val startSeconds = startPosition(resumed, request.restartFromBeginning)
        val launch = hooks.commandBuilder.build(
            executable,
            client.playUrl(hash, file.id),
            startSeconds,
            preferred.trackIndex,
        )
        logger.info { "vlc: starting ${launch.safeCommand().joinToString(" ")}" }
        val process = startProcess(launch, executable) ?: return
        // Seeded with the resume point: VLC needs a couple of seconds to answer, and
        // closing it right away must not erase a position that was already known.
        val initial = Playhead(
            position = startSeconds,
            duration = resumed?.durationSeconds ?: 0,
            finished = false,
        )
        val running = PlaybackSession(
            launch = launch,
            process = process,
            initial = initial,
            storage = { playhead -> store(hash, request.filePath, file.id, episodeId, playhead) },
            options = PlaybackSessionOptions(
                initialAudioTrackIndex = preferred.trackIndex,
                audioStorage = { stream ->
                    if (stream != null) persistChoice(hash, request.filePath, file.id, titleId, stream)
                },
            ),
        )
        session.set(running)
        _active.value = request
        val audioTarget = preferred.studioId
            ?.takeIf { preferred.trackIndex == null }
            ?.let { studioId -> AudioApplyTarget(running, launch, request, file, titleId, studioId) }
        val ownAudioJob = audioTarget?.let { startAudioApply(it) }
        // The audio job belongs to this session: a later session must not cancel it,
        // and this session's `finally` must not cancel the next session's job.
        try {
            running.track(scope)
        } finally {
            ownAudioJob?.cancel()
            session.compareAndSet(running, null)
            running.stop()
            // Only the session that is still the active one clears it: a session that
            // was replaced by a newer one must not blank the newer request.
            _active.compareAndSet(request, null)
        }
    }

    private fun startAudioApply(target: AudioApplyTarget): Job {
        audioApply?.cancel()
        return scope.launch { applyPreferredAudio(target) }.also { audioApply = it }
    }
}
