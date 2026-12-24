package com.github.korurg.feature.playback

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.playback.client.AudioStartupTarget
import com.github.korurg.feature.playback.client.PlaybackHooks
import com.github.korurg.feature.playback.client.PlaybackSession
import com.github.korurg.feature.playback.domain.PlaybackAudioPromptEvent
import com.github.korurg.feature.playback.domain.PlaybackChoice
import com.github.korurg.feature.playback.domain.PlaybackEvent
import com.github.korurg.feature.playback.domain.PlaybackSessionOptions
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.feature.playback.domain.startPosition
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.playback.PlaybackRequest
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
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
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
 * terminated when the application exits ([terminateAndSave]). Closing the window closes
 * the player, the same way it closes the TorrServer container.
 */
class PlaybackService(
    private val torrServer: TorrServerService,
    progress: WatchProgressRepository,
    private val scope: CoroutineScope,
    private val hooks: PlaybackHooks,
    audio: AudioService,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _events = MutableStateFlow<PlaybackEvent?>(null)

    /** Last user-visible outcome, consumed by the shell. */
    val events: StateFlow<PlaybackEvent?> = _events.asStateFlow()

    private val _active = MutableStateFlow<PlaybackRequest?>(null)

    /** The session currently tracked, `null` when no VLC was started by kmovie. */
    val active: StateFlow<PlaybackRequest?> = _active.asStateFlow()

    private var tracking: Job? = null

    /** One-shot settlement of the dubbing once VLC reports its real audio tracks. */
    private var audioStartup: Job? = null

    /** Post-start dubbing dialog waiting for the user, if any. */
    val pendingAudio: StateFlow<AudioChoiceRequest?> get() = audio.pendingAudio

    /**
     * The running player. An atomic reference, not a coroutine-local value: [terminate]
     * runs from a shutdown hook, on another thread, and must see it.
     */
    internal val session = AtomicReference<PlaybackSession?>(null)

    @Volatile
    private var terminated = false

    private val files = PlaybackFileService(torrServer, progress, hooks, ioDispatcher, ::publishEvent)
    private val audio = PlaybackAudioService(progress, audio, ioDispatcher, scope)

    /** Takes the last user-visible outcome, if any. */
    fun consumeEvent(): PlaybackEvent? {
        val current = _events.value
        _events.value = null
        return current
    }

    private fun publishEvent(event: PlaybackEvent) {
        _events.value = event
    }

    /** Handles a user action in the post-start dubbing dialog. */
    fun onAudioPromptEvent(event: PlaybackAudioPromptEvent) {
        when (event) {
            is PlaybackAudioPromptEvent.Picked -> audio.onPendingPicked(event.option, event.rememberForSeason)
            is PlaybackAudioPromptEvent.Rated -> audio.onPendingRatingChanged(event.option, event.rating)
            PlaybackAudioPromptEvent.Dismissed -> audio.onPendingDismissed()
        }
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
            publishEvent(PlaybackEvent.PlayerUnavailable)
            return
        }
        val previous = tracking
        tracking = scope.launch {
            previous?.cancelAndJoin()
            audioStartup?.cancelAndJoin()
            audioStartup = null
            audio.cancelPending()
            stopCurrent()
            if (terminated) return@launch
            runSession(request, executable)
        }
    }

    /** Stops the player and tracking without touching the database. */
    fun terminate() {
        terminated = true
        tracking?.cancel()
        audioStartup?.cancel()
        audioStartup = null
        audio.cancelPending()
        tracking = null
        val running = session.getAndSet(null)
        if (running != null) {
            running.stop()
        }
    }

    /** Saves the current position and stops the player. */
    suspend fun terminateAndSave() {
        terminated = true
        tracking?.cancel()
        audioStartup?.cancel()
        audioStartup = null
        audio.cancelPending()
        tracking = null
        val running = session.getAndSet(null)
        if (running != null) {
            runCatchingCancellable { running.store() }
                .onFailure { logger.error(it) { "database: cannot save watch position on exit" } }
            running.stop()
        }
    }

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
        val resumed = files.loadResume(hash, request)
        val file = files.resolvePlayableFile(request, hash) ?: return
        val episodeId = hooks.episodeResolver(request)
        val titleId = files.resolveTitleId(request)
        val preferred = audio.preferredAudio(request, resumed, titleId)
        files.markWatched(hash, request, file, episodeId, preferred)
        if (titleId != null) hooks.status.onStarted(titleId)
        val startSeconds = startPosition(resumed?.positionSeconds, request.restartFromBeginning)
        val launch = hooks.commandBuilder.build(
            executable,
            torrServer.playUrl(hash, file.id),
            startSeconds,
            preferred.trackIndex,
        )
        logger.info { "vlc: starting ${launch.safeCommand().joinToString(" ")}" }
        val process = startProcess(launch, executable) ?: return
        audio.beginStartup()
        val initial = Playhead(position = startSeconds, duration = resumed?.durationSeconds ?: 0, finished = false)
        val finishNotified = AtomicBoolean(false)
        val running = PlaybackSession(
            launch = launch,
            process = process,
            initial = initial,
            storage = sessionStorage(request, file.id, episodeId, titleId, finishNotified),
            options = PlaybackSessionOptions(
                initialAudioTrackIndex = preferred.trackIndex,
                audioStorage = audioStorage(request, file.id, titleId),
            ),
        )
        session.set(running)
        _active.value = request
        val audioTarget = AudioStartupTarget(running, launch, request, file, titleId, preferred)
        val ownAudioJob = scope.launch { audio.handleStartup(audioTarget) }.also { audioStartup = it }
        try {
            running.track(scope)
        } finally {
            ownAudioJob.cancel()
            audio.cancelPending()
            session.compareAndSet(running, null)
            running.stop()
            _active.compareAndSet(request, null)
        }
    }

    private fun audioStorage(
        request: PlaybackRequest,
        fileId: Int,
        titleId: Long?,
    ): suspend (VlcAudioStream?) -> Unit = { stream ->
        if (stream != null) {
            audio.persistChoice(
                PlaybackChoice(
                    hash = request.torrentHash.lowercase(),
                    filePath = request.filePath,
                    fileIndex = fileId,
                    titleId = titleId,
                    seasonNumber = request.seasonNumber,
                    rememberForSeason = request.rememberForSeason,
                    stream = stream,
                    audioStreams = session.get()?.audioStreams.orEmpty(),
                ),
            )
        }
    }

    private fun sessionStorage(
        request: PlaybackRequest,
        fileId: Int,
        episodeId: Long?,
        titleId: Long?,
        finishNotified: AtomicBoolean,
    ): suspend (Playhead) -> Unit = { playhead ->
        files.store(request.torrentHash.lowercase(), request.filePath, fileId, episodeId, playhead)
        if (playhead.finished && titleId != null && finishNotified.compareAndSet(false, true)) {
            hooks.status.onFinished(titleId)
        }
    }

    private fun startProcess(launch: VlcLaunch, executable: String): Process? = try {
        ProcessBuilder(launch.command).start()
    } catch (e: IOException) {
        logger.warn(e) { "vlc: cannot start $executable" }
        publishEvent(PlaybackEvent.PlayerStartFailed)
        null
    }
}
