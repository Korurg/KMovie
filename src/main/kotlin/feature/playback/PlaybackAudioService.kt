package com.github.korurg.feature.playback

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.playback.client.AudioApplyTarget
import com.github.korurg.feature.playback.client.PlaybackHooks
import com.github.korurg.feature.playback.client.VlcTrackSwitcher
import com.github.korurg.feature.playback.domain.PlaybackChoice
import com.github.korurg.feature.playback.domain.PreferredAudio
import com.github.korurg.feature.playback.domain.studioFor
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.playback.PlaybackRequest
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

private const val APPLY_PREFERRED_TIMEOUT_MS = 15_000L
private const val APPLY_PREFERRED_POLL_MS = 500L

/** Dubbing preference resolution, storage and one-shot audio track application. */
class PlaybackAudioService(
    private val progress: WatchProgressRepository,
    private val hooks: PlaybackHooks,
    private val ioDispatcher: CoroutineDispatcher,
) {
    suspend fun preferredAudio(
        request: PlaybackRequest,
        resumed: WatchProgressRecord?,
        titleId: Long?,
    ): PreferredAudio = when {
        request.audioStudioId != null -> PreferredAudio(request.audioStudioId, request.audioTrackIndex)
        resumed?.audioStudioId != null -> PreferredAudio(resumed.audioStudioId, resumed.audioTrackIndex)
        titleId != null -> PreferredAudio(loadPreferredStudio(titleId, request.seasonNumber), null)
        else -> PreferredAudio(null, null)
    }

    suspend fun applyPreferredAudio(target: AudioApplyTarget) {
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
                        PlaybackChoice(
                            hash = target.request.torrentHash.lowercase(),
                            filePath = target.request.filePath,
                            fileIndex = target.file.id,
                            titleId = target.titleId,
                            seasonNumber = target.request.seasonNumber,
                            rememberForSeason = target.request.rememberForSeason,
                            stream = match,
                            audioStreams = streams,
                        ),
                    )
                } else {
                    logger.debug { "vlc: preferred audio track ${match.streamIndex} did not apply" }
                }
                return
            }
            delay(APPLY_PREFERRED_POLL_MS)
        }
    }

    suspend fun persistChoice(choice: PlaybackChoice) = withContext(ioDispatcher) {
        runCatchingCancellable {
            val studioId = hooks.audio.rememberStudioForStreamTitle(choice.stream.title)
                ?: return@runCatchingCancellable
            val audioIndex = choice.audioStreams.indexOf(choice.stream).takeIf { it >= 0 }
            progress.saveAudioChoice(choice.hash, choice.filePath, choice.fileIndex, studioId, audioIndex)
            choice.titleId?.let { hooks.audio.rememberTitleChoice(it, studioId) }
            if (choice.rememberForSeason && choice.titleId != null && choice.seasonNumber != null) {
                hooks.audio.rememberSeasonChoice(choice.titleId, choice.seasonNumber, studioId)
            }
        }.onFailure { logger.error(it) { "database: cannot save chosen dubbing" } }
    }

    private suspend fun loadPreferredStudio(titleId: Long, seasonNumber: Int?): Long? = withContext(ioDispatcher) {
        val seasonStudio = seasonNumber?.let { season ->
            runCatchingCancellable { hooks.audio.preferredStudioForSeason(titleId, season) }
                .onFailure { logger.error(it) { "database: cannot read dubbing preference" } }
                .getOrNull()
        }
        seasonStudio ?: runCatchingCancellable { hooks.audio.preferredStudioForTitle(titleId) }
            .onFailure { logger.error(it) { "database: cannot read dubbing preference" } }
            .getOrNull()
    }
}
