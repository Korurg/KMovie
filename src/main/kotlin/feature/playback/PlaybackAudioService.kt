package com.github.korurg.feature.playback

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.audio.AudioService
import com.github.korurg.feature.playback.client.AudioStartupTarget
import com.github.korurg.feature.playback.client.VlcTrackSwitcher
import com.github.korurg.feature.playback.domain.PlaybackChoice
import com.github.korurg.feature.playback.domain.PreferredAudio
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.feature.playback.mapper.audioName
import com.github.korurg.feature.playback.mapper.studioId
import com.github.korurg.feature.playback.mapper.toAudioOption
import com.github.korurg.shared.audio.AudioChoiceRequest
import com.github.korurg.shared.audio.AudioChoiceResult
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.playback.PlaybackRequest
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

private const val APPLY_PREFERRED_TIMEOUT_MS = 15_000L
private const val APPLY_PREFERRED_POLL_MS = 500L

/** Dubbing preference resolution, storage, post-start choice and one-shot audio application. */
class PlaybackAudioService(
    private val progress: WatchProgressRepository,
    private val audio: AudioService,
    private val ioDispatcher: CoroutineDispatcher,
    private val scope: CoroutineScope,
    private val switchTrack: suspend (VlcLaunch, Int) -> Boolean = VlcTrackSwitcher::selectAudioTrack,
) {
    private val lock = Any()
    private val _pendingAudio = MutableStateFlow<AudioChoiceRequest?>(null)
    private var pendingDeferred: CompletableDeferred<AudioChoiceResult?>? = null
    private var pendingStreams: List<VlcAudioStream> = emptyList()
    private var startupResolved = true
    private var deferredAutoChoice: PlaybackChoice? = null

    /** Post-start dubbing dialog waiting for the user, if any. */
    val pendingAudio: StateFlow<AudioChoiceRequest?> = _pendingAudio.asStateFlow()

    suspend fun preferredAudio(
        request: PlaybackRequest,
        resumed: WatchProgressRecord?,
        titleId: Long?,
    ): PreferredAudio = when {
        request.audioStudioId != null -> PreferredAudio(request.audioStudioId, request.audioTrackIndex)

        resumed?.audioStudioId != null -> PreferredAudio(resumed.audioStudioId, resumed.audioTrackIndex)

        titleId != null -> PreferredAudio(
            withContext(ioDispatcher) {
                val seasonStudio = request.seasonNumber?.let { season ->
                    runCatchingCancellable { audio.preferredForSeason(titleId, season).studioId() }
                        .onFailure { logger.error(it) { "database: cannot read dubbing preference" } }
                        .getOrNull()
                }
                seasonStudio ?: runCatchingCancellable { audio.preferredForTitle(titleId).studioId() }
                    .onFailure { logger.error(it) { "database: cannot read dubbing preference" } }
                    .getOrNull()
            },
            null,
        )

        else -> PreferredAudio(null, null)
    }

    /** Starts one session: choices reported before the startup decision are held back. */
    fun beginStartup() {
        synchronized(lock) {
            startupResolved = false
            deferredAutoChoice = null
        }
    }

    suspend fun persistChoice(choice: PlaybackChoice) {
        val held = synchronized(lock) {
            if (!startupResolved) {
                deferredAutoChoice = choice
                true
            } else {
                false
            }
        }
        if (held) return
        withContext(ioDispatcher) {
            runCatchingCancellable {
                val name = choice.stream.title?.takeIf { it.isNotBlank() } ?: choice.stream.language
                val studioId = audio.rememberStreamTitle(name).studioId() ?: return@runCatchingCancellable
                val audioIndex = choice.audioStreams.indexOf(choice.stream).takeIf { it >= 0 }
                progress.saveAudioChoice(choice.hash, choice.filePath, choice.fileIndex, studioId, audioIndex)
                choice.titleId?.let { audio.rememberTitleChoice(it, studioId) }
                if (choice.rememberForSeason && choice.titleId != null && choice.seasonNumber != null) {
                    audio.rememberSeasonChoice(choice.titleId, choice.seasonNumber, studioId)
                }
            }.onFailure { logger.error(it) { "database: cannot save chosen dubbing" } }
        }
    }

    /** Applies a studio rating from the post-start dialog and republishes its options. */
    fun onPendingRatingChanged(option: AudioOption, rating: Int) {
        scope.launch {
            val (token, streams) = synchronized(lock) { pendingDeferred to pendingStreams }
            if (token == null || streams.isEmpty()) return@launch
            withContext(ioDispatcher) {
                runCatchingCancellable { audio.rate(option, rating) }
                    .onFailure { logger.error(it) { "database: cannot save the audio rating" } }
            }
            val updated = withContext(ioDispatcher) {
                runCatchingCancellable {
                    streams.mapIndexed { index, stream ->
                        stream.toAudioOption(index, audio.optionForName(stream.audioName(), index))
                    }
                }
                    .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
                    .getOrDefault(emptyList())
            }
            if (updated.isEmpty()) return@launch
            synchronized(lock) {
                if (pendingDeferred === token && pendingStreams === streams) {
                    _pendingAudio.value?.let { current ->
                        _pendingAudio.value = current.copy(options = updated)
                    }
                }
            }
        }
    }

    /** Answers the post-start dialog with the chosen option. */
    fun onPendingPicked(option: AudioOption, rememberForSeason: Boolean) {
        val deferred = synchronized(lock) {
            val pending = pendingDeferred ?: return
            pendingDeferred = null
            pendingStreams = emptyList()
            _pendingAudio.value = null
            pending
        }
        deferred.complete(AudioChoiceResult(option, rememberForSeason))
    }

    /** Dismisses the post-start dialog, keeping the currently playing track. */
    fun onPendingDismissed() {
        val deferred = synchronized(lock) {
            val pending = pendingDeferred
            pendingDeferred = null
            pendingStreams = emptyList()
            _pendingAudio.value = null
            pending
        }
        deferred?.complete(null)
    }

    /** Cancels a waiting post-start dialog when its session ends. */
    fun cancelPending() {
        onPendingDismissed()
    }

    /**
     * Waits for the real audio tracks of the started session, applies the remembered
     * studio when it is there, and otherwise offers the real tracks in the dialog.
     */
    suspend fun handleStartup(target: AudioStartupTarget) {
        val streams = awaitAudioStreams(target)
        if (streams.isEmpty()) {
            finishStartup(forced = null, persistDeferred = true)
            return
        }
        val preferred = target.preferred
        val match = preferred.studioId?.let { studioId ->
            withContext(ioDispatcher) {
                streams.firstOrNull { stream ->
                    val resolved = runCatchingCancellable {
                        audio.findStudioForTitle(stream.title).studioId()
                    }
                        .onFailure { logger.error(it) { "database: cannot resolve the studio of a VLC stream" } }
                        .getOrNull()
                    resolved == studioId
                }
            }
        }
        if (preferred.studioId != null && match != null) {
            if (preferred.trackIndex == null) {
                if (switchTrack(target.launch, match.streamIndex)) {
                    logger.debug { "vlc: switched to the preferred audio track ${match.streamIndex}" }
                    finishStartup(
                        forced = playbackChoiceFor(target, match, streams, target.request.rememberForSeason),
                        persistDeferred = false,
                    )
                } else {
                    logger.debug { "vlc: preferred audio track ${match.streamIndex} did not apply" }
                    finishStartup(forced = null, persistDeferred = false)
                }
            } else {
                finishStartup(forced = null, persistDeferred = true)
            }
            return
        }
        val options = withContext(ioDispatcher) {
            runCatchingCancellable {
                streams.mapIndexed { index, stream ->
                    stream.toAudioOption(index, audio.optionForName(stream.audioName(), index))
                }
            }
                .onFailure { logger.error(it) { "audio: cannot read the audio options" } }
                .getOrDefault(emptyList())
        }
        if (options.isEmpty()) {
            finishStartup(forced = null, persistDeferred = true)
            return
        }
        val canRemember = target.titleId != null && target.request.seasonNumber != null
        val result = awaitPrompt(
            streams,
            AudioChoiceRequest(options = options, canRememberForSeason = canRemember),
        )
        val chosen = result?.let { applyPromptResult(target, streams, it, canRemember) }
        finishStartup(forced = chosen, persistDeferred = false)
    }

    private suspend fun awaitPrompt(streams: List<VlcAudioStream>, request: AudioChoiceRequest): AudioChoiceResult? {
        val answer = CompletableDeferred<AudioChoiceResult?>()
        synchronized(lock) {
            pendingDeferred = answer
            pendingStreams = streams
            _pendingAudio.value = request
        }
        return try {
            answer.await()
        } finally {
            synchronized(lock) {
                if (pendingDeferred === answer) {
                    pendingDeferred = null
                    pendingStreams = emptyList()
                    _pendingAudio.value = null
                }
            }
        }
    }

    private suspend fun applyPromptResult(
        target: AudioStartupTarget,
        streams: List<VlcAudioStream>,
        result: AudioChoiceResult,
        canRemember: Boolean,
    ): PlaybackChoice? {
        val stream = result.option.audioTrackIndex?.let { streams.getOrNull(it) } ?: return null
        if (!switchTrack(target.launch, stream.streamIndex)) {
            logger.debug { "vlc: post-start audio track ${stream.streamIndex} did not apply" }
            return null
        }
        logger.debug { "vlc: switched to the chosen audio track ${stream.streamIndex}" }
        return playbackChoiceFor(target, stream, streams, result.rememberForSeason && canRemember)
    }

    private suspend fun finishStartup(forced: PlaybackChoice?, persistDeferred: Boolean) {
        val deferredChoice = synchronized(lock) {
            startupResolved = true
            val choice = deferredAutoChoice
            deferredAutoChoice = null
            choice
        }
        when {
            forced != null -> persistChoice(forced)
            persistDeferred -> deferredChoice?.let { persistChoice(it) }
        }
    }
}

private suspend fun awaitAudioStreams(target: AudioStartupTarget): List<VlcAudioStream> {
    val deadline = System.currentTimeMillis() + APPLY_PREFERRED_TIMEOUT_MS
    while (System.currentTimeMillis() < deadline && target.running.isRunning) {
        val streams = target.running.audioStreams
        if (streams.isNotEmpty()) return streams
        delay(APPLY_PREFERRED_POLL_MS)
    }
    return target.running.audioStreams
}

private fun playbackChoiceFor(
    target: AudioStartupTarget,
    stream: VlcAudioStream,
    streams: List<VlcAudioStream>,
    rememberForSeason: Boolean,
): PlaybackChoice = PlaybackChoice(
    hash = target.request.torrentHash.lowercase(),
    filePath = target.request.filePath,
    fileIndex = target.file.id,
    titleId = target.titleId,
    seasonNumber = target.request.seasonNumber,
    rememberForSeason = rememberForSeason,
    stream = stream,
    audioStreams = streams,
)
