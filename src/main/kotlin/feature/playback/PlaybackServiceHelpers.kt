package com.github.korurg.feature.playback

import com.github.korurg.database.domain.WatchPositionUpdate
import com.github.korurg.database.domain.WatchProgressRecord
import com.github.korurg.database.domain.WatchStartRequest
import com.github.korurg.feature.playback.domain.PlaybackRequest
import com.github.korurg.feature.playback.domain.Playhead
import com.github.korurg.feature.playback.domain.VlcLaunch
import com.github.korurg.feature.torrserver.exception.TorrServerRequestException
import com.github.korurg.feature.torrserver.exception.TorrServerUnavailableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.torrent.TorrentFile
import com.github.korurg.ui.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.withContext
import java.io.IOException

private val logger = KotlinLogging.logger {}

internal suspend fun PlaybackService.loadResume(hash: String, request: PlaybackRequest): WatchProgressRecord? =
    withContext(ioDispatcher) {
        runCatchingCancellable { progress.find(hash, request.filePath) }
            .onFailure { logger.error(it) { "database: cannot read watch progress" } }
            .getOrNull()
    }

internal suspend fun PlaybackService.resolvePlayableFile(request: PlaybackRequest, hash: String): TorrentFile? {
    if (!ensurePlayable(hash)) {
        notice(MessageKey.TORRENT_ADD_FAILED)
        return null
    }
    val file = resolveFile(request)
    if (file == null) {
        logger.warn { "vlc: file is not in the torrent: ${request.filePath}" }
        notice(MessageKey.TORRSERVER_FILE_MISSING)
    }
    return file
}

// The title is resolved the same way as the episode, for the dubbing preference:
// an explicit title the card named wins, otherwise the episode mapping says it.
internal suspend fun PlaybackService.resolveTitleId(request: PlaybackRequest): Long? =
    request.titleId ?: withContext(ioDispatcher) {
        runCatchingCancellable { hooks.titleResolver(request) }
            .onFailure { logger.error(it) { "database: cannot read title for dubbing" } }
            .getOrNull()
    }

internal suspend fun PlaybackService.markWatched(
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

internal fun PlaybackService.startProcess(launch: VlcLaunch, executable: String): Process? = try {
    ProcessBuilder(launch.command).start()
} catch (e: IOException) {
    logger.warn(e) { "vlc: cannot start $executable" }
    notice(MessageKey.VLC_START_FAILED)
    null
}

internal suspend fun PlaybackService.store(
    hash: String,
    filePath: String,
    fileIndex: Int,
    episodeId: Long?,
    playhead: Playhead,
) = withContext(ioDispatcher) {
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

/**
 * Identifies the file to play. It is called after the torrent is awake, so the
 * live file list is available; a library-only torrent falls back to the list the
 * server persisted in `data`.
 */
internal suspend fun PlaybackService.resolveFile(request: PlaybackRequest): TorrentFile? {
    val status = runCatchingCancellable { client.status(request.torrentHash) }
        .onFailure { error ->
            if (error is TorrServerUnavailableException || error is TorrServerRequestException) {
                logger.debug(error) { "torrserver: cannot read the file list for playback" }
            } else {
                logger.error(error) { "torrserver: cannot read the file list for playback" }
            }
        }
        .getOrNull()
    return pickFile(status?.allFiles.orEmpty(), request)
}

/**
 * Makes sure `/play` will answer. TorrServer unloads a torrent about 30 s after
 * the last reader (see "Lifecycle" in docs/torrserver.md), and `/play` for an
 * unloaded hash answers 500, so anything that is not loaded right now is re-added
 * by hash — `add` returns the existing library torrent instead of duplicating it.
 */
internal suspend fun PlaybackService.ensurePlayable(hash: String): Boolean {
    val status = runCatchingCancellable { client.status(hash) }
        .onFailure { error ->
            if (error is TorrServerUnavailableException || error is TorrServerRequestException) {
                logger.debug(error) { "torrserver: cannot check the torrent before playback" }
            } else {
                logger.error(error) { "torrserver: cannot check the torrent before playback" }
            }
        }
        .getOrNull()
    if (status?.state?.inMemory == true) return true
    return runCatchingCancellable {
        val woken = client.add(hash, saveToDb = true)
        // Metadata may still be on its way: `add` answers before the file list
        // exists. Waiting keeps `/play` from answering 500 to VLC's first request.
        client.awaitFiles(woken.hash)
        true
    }.onFailure { error ->
        if (error is TorrServerUnavailableException || error is TorrServerRequestException) {
            logger.warn(error) { "torrserver: cannot wake $hash for playback" }
        } else {
            logger.error(error) { "torrserver: cannot wake $hash for playback" }
        }
    }.getOrDefault(false)
}
