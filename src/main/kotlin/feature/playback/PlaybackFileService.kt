package com.github.korurg.feature.playback

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.WatchPositionUpdate
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.database.domain.application.WatchStartRequest
import com.github.korurg.feature.playback.client.PlaybackHooks
import com.github.korurg.feature.playback.domain.PlaybackEvent
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.PreferredAudio
import com.github.korurg.feature.playback.domain.pickFile
import com.github.korurg.feature.torrserver.TorrServerService
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.error.TorrServerRequestException
import com.github.korurg.shared.error.TorrServerUnavailableException
import com.github.korurg.shared.error.findCause
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/** File resolution and watch-progress persistence for playback. */
class PlaybackFileService(
    private val torrServer: TorrServerService,
    private val progress: WatchProgressRepository,
    private val hooks: PlaybackHooks,
    private val ioDispatcher: CoroutineDispatcher,
    private val onEvent: (PlaybackEvent) -> Unit,
) {
    suspend fun loadResume(hash: String, request: PlaybackRequest): WatchProgressRecord? = withContext(ioDispatcher) {
        runCatchingCancellable { progress.find(hash, request.filePath) }
            .onFailure { logger.error(it) { "database: cannot read watch progress" } }
            .getOrNull()
    }

    suspend fun resolvePlayableFile(request: PlaybackRequest, hash: String): TorrentFile? {
        if (!ensurePlayable(hash)) {
            onEvent(PlaybackEvent.TorrentWakeFailed)
            return null
        }
        val file = resolveFile(request)
        if (file == null) {
            logger.warn { "vlc: file is not in the torrent: ${request.filePath}" }
            onEvent(PlaybackEvent.FileMissing)
        }
        return file
    }

    suspend fun resolveTitleId(request: PlaybackRequest): Long? = request.titleId ?: withContext(ioDispatcher) {
        runCatchingCancellable { hooks.titleResolver(request) }
            .onFailure { logger.error(it) { "database: cannot read title for dubbing" } }
            .getOrNull()
    }

    suspend fun markWatched(
        hash: String,
        request: PlaybackRequest,
        file: TorrentFile,
        episodeId: Long?,
        preferred: PreferredAudio,
    ) {
        withContext(ioDispatcher) {
            runCatchingCancellable {
                progress.markWatched(
                    WatchStartRequest(
                        torrentHash = hash,
                        filePath = request.filePath,
                        fileIndex = file.id,
                        episodeId = episodeId,
                        audioStudioId = preferred.studioId,
                        audioTrackIndex = preferred.trackIndex,
                    ),
                )
            }.onFailure { logger.error(it) { "database: cannot mark watched" } }
        }
    }

    suspend fun store(hash: String, filePath: String, fileIndex: Int, episodeId: Long?, playhead: Playhead) {
        withContext(ioDispatcher) {
            progress.savePosition(
                WatchPositionUpdate(
                    torrentHash = hash,
                    filePath = filePath,
                    fileIndex = fileIndex,
                    positionSeconds = playhead.position,
                    durationSeconds = playhead.duration,
                    finished = playhead.finished,
                    episodeId = episodeId,
                ),
            )
        }
    }

    private suspend fun resolveFile(request: PlaybackRequest): TorrentFile? {
        val status = runCatchingCancellable { torrServer.status(request.torrentHash) }
            .onFailure { error ->
                if (error.findCause<TorrServerUnavailableException>() != null ||
                    error.findCause<TorrServerRequestException>() != null
                ) {
                    logger.debug(error) { "torrserver: cannot read the file list for playback" }
                } else {
                    logger.error(error) { "torrserver: cannot read the file list for playback" }
                }
            }
            .getOrNull()
        return pickFile(status?.allFiles.orEmpty(), request)
    }

    private suspend fun ensurePlayable(hash: String): Boolean {
        val status = runCatchingCancellable { torrServer.status(hash) }
            .onFailure { error ->
                if (error.findCause<TorrServerUnavailableException>() != null ||
                    error.findCause<TorrServerRequestException>() != null
                ) {
                    logger.debug(error) { "torrserver: cannot check the torrent before playback" }
                } else {
                    logger.error(error) { "torrserver: cannot check the torrent before playback" }
                }
            }
            .getOrNull()
        if (status?.state?.inMemory == true) return true
        return runCatchingCancellable {
            val woken = torrServer.addTorrent(hash, saveToDb = true)
            // Metadata may still be on its way: `add` answers before the file list
            // exists. Waiting keeps `/play` from answering 500 to VLC's first request.
            torrServer.awaitFiles(woken.hash)
            true
        }.onFailure { error ->
            if (error.findCause<TorrServerUnavailableException>() != null ||
                error.findCause<TorrServerRequestException>() != null
            ) {
                logger.warn(error) { "torrserver: cannot wake $hash for playback" }
            } else {
                logger.error(error) { "torrserver: cannot wake $hash for playback" }
            }
        }.getOrDefault(false)
    }
}
