package com.github.korurg.vlc

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.torrserver.api.response.TorrentFile
import com.github.korurg.torrserver.client.TorrServerClient
import com.github.korurg.vlc.domain.PlaybackRequest
import com.github.korurg.vlc.domain.Playhead
import io.github.oshai.kotlinlogging.KotlinLogging
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val logger = KotlinLogging.logger {}

/**
 * Plays a TorrServer file through VLC and remembers where the user stopped.
 *
 * Three things happen per session:
 * 1. the torrent is made playable — `/play` answers 500 for a torrent the server has
 *    unloaded, so a dropped hash is re-added from the library before VLC starts;
 * 2. resume position is read from the database and passed as `--start-time`;
 * 3. while VLC runs, its own HTTP interface reports the playhead, which is written
 *    back to the database.
 *
 * VLC is a child of this application: one session is alive at a time, and it is
 * terminated when the application exits ([terminate]). Closing the window closes the
 * player, the same way it closes the TorrServer container.
 */
class PlaybackService(
    private val client: TorrServerClient,
    private val progress: WatchProgressRepository,
    private val scope: CoroutineScope,
    private val executableProvider: () -> String,
    private val commandBuilder: VlcCommandBuilder = VlcCommandBuilder(),
    /**
     * Resolves the episode a request plays, when the file name names one.
     *
     * The mapping already exists when the card started the playback: the episode list
     * was built from the same file list. Asking here keeps the player free of the
     * episode model, and a title with no mapping simply counts no episode.
     */
    private val episodeResolver: suspend (PlaybackRequest) -> Long? = { null },
) {
    private val _notices = MutableStateFlow<String?>(null)

    /** Last user-visible outcome, consumed by the screen that started playback. */
    val notices: StateFlow<String?> = _notices.asStateFlow()

    private val _active = MutableStateFlow<PlaybackRequest?>(null)

    /** The session currently tracked, `null` when no VLC was started by kmovie. */
    val active: StateFlow<PlaybackRequest?> = _active.asStateFlow()

    private var tracking: Job? = null

    /**
     * The running player. An atomic reference, not a coroutine-local value: [terminate]
     * runs from a shutdown hook, on another thread, and must see it.
     */
    private val session = AtomicReference<PlaybackSession?>(null)

    @Volatile
    private var terminated = false

    fun consumeNotice(): String? {
        val current = _notices.value
        _notices.value = null
        return current
    }

    private fun notice(key: String) {
        _notices.value = key
    }

    /**
     * Opens [request] in a new VLC window. Returns immediately: the process and the
     * tracking loop live in the service scope, so switching screens does not stop
     * playback.
     */
    fun play(request: PlaybackRequest) {
        val executable = executableProvider().trim()
        if (executable.isEmpty()) {
            notice("vlcNotConfigured")
            return
        }
        // One player at a time: a second Watch replaces the first film instead of
        // leaving an untracked window behind.
        tracking?.cancel()
        stopCurrent()
        tracking = scope.launch {
            runSession(request, executable)
        }
    }

    /**
     * Stops the player and tracking. Called on application exit, so VLC never
     * outlives the window it was started from.
     *
     * The position is written here, before the player goes away: cancelling the
     * tracking coroutine could otherwise drop the last few seconds of the session.
     */
    fun terminate() {
        terminated = true
        tracking?.cancel()
        tracking = null
        val running = session.getAndSet(null)
        if (running != null) {
            runCatching {
                runBlocking { running.store() }
            }.onFailure { logger.warn(it) { "database: cannot save watch position on exit" } }
            running.stop()
        }
    }

    private fun stopCurrent() {
        session.getAndSet(null)?.let {
            runCatching { runBlocking { it.store() } }
                .onFailure { cause -> logger.warn(cause) { "database: cannot save watch position" } }
            it.stop()
        }
    }

    private suspend fun runSession(request: PlaybackRequest, executable: String) {
        if (terminated) return
        val hash = request.torrentHash.lowercase()
        val resumed = withContext(Dispatchers.IO) {
            runCatching { progress.find(hash, request.filePath) }
                .onFailure { logger.warn(it) { "database: cannot read watch progress" } }
                .getOrNull()
        }
        val file = run {
            if (!ensurePlayable(hash)) {
                notice("torrServerAddFailed")
                return
            }
            resolveFile(request)
        } ?: run {
            notice("torrServerFileMissing")
            return
        }
        // The episode is resolved before the session starts, so the progress row
        // carries it from the first write: the series block reads the history through
        // the episode, and a hint that arrives later would only reach the last save.
        val episodeId = episodeResolver(request)
        withContext(Dispatchers.IO) {
            runCatching {
                progress.markWatched(hash, request.filePath, file.id, episodeId)
            }.onFailure { logger.warn(it) { "database: cannot mark watched" } }
        }

        // A finished file starts over; anything else resumes.
        val startSeconds = resumePosition(resumed)
        val launch = commandBuilder.build(executable, client.playUrl(hash, file.id), startSeconds)
        logger.info { "vlc: starting ${launch.command.joinToString(" ")}" }
        val process = try {
            ProcessBuilder(launch.command).start()
        } catch (e: Exception) {
            logger.warn(e) { "vlc: cannot start $executable" }
            notice("vlcStartFailed")
            return
        }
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
        )
        session.set(running)
        _active.value = request
        try {
            running.track(scope)
        } finally {
            session.compareAndSet(running, null)
            running.stop()
            _active.value = null
        }
    }

    private suspend fun store(
        hash: String,
        filePath: String,
        fileIndex: Int,
        episodeId: Long?,
        playhead: Playhead,
    ) = withContext(Dispatchers.IO) {
        progress.savePosition(
            torrentHash = hash,
            filePath = filePath,
            fileIndex = fileIndex,
            positionSeconds = playhead.position,
            durationSeconds = playhead.duration,
            finished = playhead.finished,
            episodeId = episodeId,
        )
    }

    /**
     * Identifies the file to play. It is called after the torrent is awake, so the
     * live file list is available; a library-only torrent falls back to the list the
     * server persisted in `data`.
     */
    private suspend fun resolveFile(request: PlaybackRequest): TorrentFile? {
        val status = runCatching { client.status(request.torrentHash) }.getOrNull()
        return pickFile(status?.allFiles.orEmpty(), request)
    }

    /**
     * Makes sure `/play` will answer. TorrServer unloads a torrent about 30 s after
     * the last reader (docs/torrserver.md, 7), and `/play` for an unloaded hash
     * answers 500, so anything that is not loaded right now is re-added by hash —
     * `add` returns the existing library torrent instead of duplicating it.
     */
    private suspend fun ensurePlayable(hash: String): Boolean {
        val status = runCatching { client.status(hash) }.getOrNull()
        if (status?.state?.inMemory == true) return true
        return runCatching {
            val woken = client.add(hash, saveToDb = true)
            // Metadata may still be on its way: `add` answers before the file list
            // exists. Waiting keeps `/play` from answering 500 to VLC's first request.
            client.awaitFiles(woken.hash)
            true
        }.onFailure { logger.warn(it) { "torrserver: cannot wake $hash for playback" } }
            .getOrDefault(false)
    }
}
