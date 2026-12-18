package com.github.korurg.feature.playback

import com.github.korurg.database.domain.WatchProgressRecord
import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.playback.domain.VlcAudioStream
import com.github.korurg.shared.coroutines.runCatchingCancellable
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

// The preferred dubbing, in order: the picker's explicit choice, the choice this
// file remembers, the title-wide one. The remembered index belongs to this file,
// so only it can travel through `--audio-track`; a title-wide studio has no index
// here and is applied after the player starts, once its stream list is known.
internal suspend fun PlaybackService.preferredAudio(
    request: PlaybackRequest,
    resumed: WatchProgressRecord?,
    titleId: Long?,
): PreferredAudio = when {
    request.audioStudioId != null -> PreferredAudio(request.audioStudioId, request.audioTrackIndex)
    resumed?.audioStudioId != null -> PreferredAudio(resumed.audioStudioId, resumed.audioTrackIndex)
    titleId != null -> PreferredAudio(loadPreferredStudio(titleId), null)
    else -> PreferredAudio(null, null)
}

private suspend fun PlaybackService.loadPreferredStudio(titleId: Long): Long? = withContext(ioDispatcher) {
    runCatchingCancellable { hooks.audio.preferredStudioForTitle(titleId) }
        .onFailure { logger.error(it) { "database: cannot read dubbing preference" } }
        .getOrNull()
}

/**
 * Applies a preferred studio that had no track index at launch.
 *
 * The index belongs to the file the choice was remembered for, so for a
 * title-wide preference on a new file the launch cannot name a track. Once
 * VLC reports its stream list, the one whose title resolves to the studio
 * is selected over the HTTP interface and remembered for this file.
 */
internal suspend fun PlaybackService.applyPreferredAudio(target: AudioApplyTarget) {
    val deadline = System.currentTimeMillis() + APPLY_PREFERRED_TIMEOUT_MS
    while (System.currentTimeMillis() < deadline && target.running.isRunning) {
        val streams = target.running.audioStreams
        if (streams.isNotEmpty()) {
            val match = streams.firstOrNull { stream ->
                withContext(ioDispatcher) {
                    runCatchingCancellable { hooks.audio.studioFor(stream) }
                        .onFailure { logger.error(it) { "database: cannot resolve the studio of a VLC stream" } }
                        .getOrNull() == target.studioId
                }
            }
            if (match == null) return
            if (VlcTrackSwitcher.selectAudioTrack(target.launch, match.streamIndex)) {
                logger.debug { "vlc: switched to the preferred audio track ${match.streamIndex}" }
                persistChoice(
                    target.request.torrentHash.lowercase(),
                    target.request.filePath,
                    target.file.id,
                    target.titleId,
                    match,
                )
            } else {
                logger.debug { "vlc: preferred audio track ${match.streamIndex} did not apply" }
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
internal suspend fun PlaybackService.persistChoice(
    hash: String,
    filePath: String,
    fileIndex: Int,
    titleId: Long?,
    stream: VlcAudioStream,
) = withContext(ioDispatcher) {
    runCatchingCancellable {
        val studioId = hooks.audio.rememberStudioForStreamTitle(stream.title) ?: return@runCatchingCancellable
        val audioIndex = session.get()?.audioStreams?.indexOf(stream)?.takeIf { it >= 0 }
        progress.saveAudioChoice(hash, filePath, fileIndex, studioId, audioIndex)
        titleId?.let { hooks.audio.rememberTitleChoice(it, studioId) }
    }.onFailure { logger.error(it) { "database: cannot save chosen dubbing" } }
}

private const val APPLY_PREFERRED_TIMEOUT_MS = 15_000L
private const val APPLY_PREFERRED_POLL_MS = 500L
