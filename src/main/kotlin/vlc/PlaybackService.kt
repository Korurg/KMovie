package com.github.korurg.vlc

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.torrserver.api.response.TorrentFile
import com.github.korurg.torrserver.client.TorrServerClient
import com.github.korurg.vlc.domain.PlaybackRequest
import com.github.korurg.vlc.domain.Playhead
import com.github.korurg.vlc.domain.VlcAudioStream
import io.github.oshai.kotlinlogging.KotlinLogging
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private val audio: AudioService,
    /**
     * Resolves the title a request belongs to, when the card did not name one.
     *
     * The per-title dubbing preference is written through it, the same way the
     * episode mapping is read back: the player never talks to the title model.
     */
    private val titleResolver: suspend (PlaybackRequest) -> Long? = { null },
) {
    private val _notices = MutableStateFlow<String?>(null)

    /** Last user-visible outcome, consumed by the screen that started playback. */
    val notices: StateFlow<String?> = _notices.asStateFlow()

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
        audioApply?.cancel()
        audioApply = null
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
        audioApply?.cancel()
        audioApply = null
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
        // The title is resolved the same way, for the dubbing preference: an
        // explicit title the card named wins, otherwise the episode mapping says it.
        val titleId = request.titleId ?: withContext(Dispatchers.IO) {
            runCatching { titleResolver(request) }
                .onFailure { logger.warn(it) { "database: cannot read title for dubbing" } }
                .getOrNull()
        }
        // The preferred dubbing, in order: the picker's explicit choice, the
        // choice this file remembers, the title-wide one. The remembered index
        // belongs to this file, so only it can travel through `--audio-track`;
        // a title-wide studio has no index here and is applied after the player
        // starts, once its stream list is known.
        val preferredStudioId: Long?
        val preferredAudioIndex: Int?
        when {
            request.audioStudioId != null -> {
                preferredStudioId = request.audioStudioId
                preferredAudioIndex = request.audioTrackIndex
            }
            resumed?.audioStudioId != null -> {
                preferredStudioId = resumed.audioStudioId
                preferredAudioIndex = resumed.audioTrackIndex
            }
            titleId != null -> {
                val preferred = withContext(Dispatchers.IO) {
                    runCatching { audio.preferredForTitle(titleId) }
                        .onFailure { logger.warn(it) { "database: cannot read dubbing preference" } }
                        .getOrNull()
                }
                preferredStudioId = preferred?.id
                preferredAudioIndex = null
            }
            else -> {
                preferredStudioId = null
                preferredAudioIndex = null
            }
        }
        withContext(Dispatchers.IO) {
            runCatching {
                progress.markWatched(hash, request.filePath, file.id, episodeId, preferredStudioId, preferredAudioIndex)
            }.onFailure { logger.warn(it) { "database: cannot mark watched" } }
        }

        // A finished file starts over; anything else resumes.
        val startSeconds = resumePosition(resumed)
        val launch = commandBuilder.build(executable, client.playUrl(hash, file.id), startSeconds, preferredAudioIndex)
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
            initialAudioTrackIndex = preferredAudioIndex,
            audioStorage = { stream -> if (stream != null) persistChoice(hash, request.filePath, file.id, titleId, stream) },
        )
        session.set(running)
        _active.value = request
        if (preferredStudioId != null && preferredAudioIndex == null) {
            audioApply?.cancel()
            audioApply = scope.launch {
                applyPreferredAudio(running, launch, hash, request.filePath, file.id, titleId, preferredStudioId)
            }
        }
        try {
            running.track(scope)
        } finally {
            audioApply?.cancel()
            audioApply = null
            session.compareAndSet(running, null)
            running.stop()
            _active.value = null
        }
    }

    /**
     * Applies a preferred studio that had no track index at launch.
     *
     * The index belongs to the file the choice was remembered for, so for a
     * title-wide preference on a new file the launch cannot name a track. Once
     * VLC reports its stream list, the one whose title resolves to the studio
     * is selected over the HTTP interface and remembered for this file.
     */
    private suspend fun applyPreferredAudio(
        running: PlaybackSession,
        launch: com.github.korurg.vlc.domain.VlcLaunch,
        hash: String,
        filePath: String,
        fileIndex: Int,
        titleId: Long?,
        studioId: Long,
    ) {
        val deadline = System.currentTimeMillis() + APPLY_PREFERRED_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline && running.isRunning) {
            val streams = running.audioStreams
            if (streams.isNotEmpty()) {
                val match = streams.firstOrNull { stream ->
                    withContext(Dispatchers.IO) {
                        runCatching { audio.findStudioForTitle(stream.title) }.getOrNull()?.id == studioId
                    }
                }
                if (match == null) return
                if (VlcTrackSwitcher.selectAudioTrack(launch, match.streamIndex)) {
                    persistChoice(hash, filePath, fileIndex, titleId, match)
                }
                return
            }
            delay(APPLY_PREFERRED_POLL_MS)
        }
    }

    /**
     * Remembers one playing stream: learns its studio, stores it for the file
     * and for the title. A generic stream name (no studio in it) is skipped.
     */
    private suspend fun persistChoice(
        hash: String,
        filePath: String,
        fileIndex: Int,
        titleId: Long?,
        stream: VlcAudioStream,
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val studio = audio.rememberStreamTitle(stream.title) ?: return@withContext
            val audioIndex = session.get()?.audioStreams?.indexOf(stream)?.takeIf { it >= 0 }
            progress.saveAudioChoice(hash, filePath, fileIndex, studio.id, audioIndex)
            titleId?.let { audio.rememberTitleChoice(it, studio.id) }
        }.onFailure { logger.warn(it) { "database: cannot save chosen dubbing" } }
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

    private companion object {
        /** How long a preferred studio without a track index waits for the stream list. */
        const val APPLY_PREFERRED_TIMEOUT_MS = 15_000L
        const val APPLY_PREFERRED_POLL_MS = 500L
    }
}
