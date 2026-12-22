package com.github.korurg.feature.collection

import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.collection.domain.CollectionPlayOutcome
import com.github.korurg.feature.collection.domain.CollectionPlaybackPort
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.shared.playback.PlaybackRequest
import com.github.korurg.shared.torrent.TorrentFile
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Collection playback and history actions.
 *
 * Resume and restart play the latest history file of a title with its [PlaybackRequest.titleId],
 * so playback status transitions and dubbing preference know the title. Deleting history
 * removes only watch progress rows; the stored status and favourite mark stay.
 */
internal class CollectionActionService(
    private val historyService: CollectionHistoryService,
    private val progress: WatchProgressRepository,
    private val playbackPort: CollectionPlaybackPort,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Whether TorrServer is running and collection playback can start now. */
    val playbackAvailable: StateFlow<Boolean> get() = playbackPort.available

    /**
     * Plays the latest watched file of [titleId].
     *
     * [restartFromBeginning] starts the file from zero instead of its saved position.
     * The outcome is [CollectionPlayOutcome.STARTED] once the request is handed to the player.
     */
    suspend fun play(titleId: Long, restartFromBeginning: Boolean = false): CollectionPlayOutcome =
        withContext(ioDispatcher) {
            if (!playbackPort.available.value) return@withContext unavailable(titleId)
            val history = runCatchingCancellable { historyService.loadByTitle() }
                .onFailure { logger.error(it) { "collection: cannot read history of title $titleId for playback" } }
                .getOrNull()
                ?: return@withContext CollectionPlayOutcome.FAILED
            val latest = history[titleId].orEmpty().maxByOrNull { it.lastWatchedAt }
                ?: return@withContext missingHistory(titleId)
            start(titleId, latest, restartFromBeginning)
        }

    /** Deletes watch progress of [titleId], keeping its status and favourite mark. */
    suspend fun deleteHistory(titleId: Long): Result<Unit> = withContext(ioDispatcher) {
        runCatchingCancellable {
            val rows = historyService.loadByTitle()[titleId].orEmpty()
            progress.delete(
                torrentHashes = rows.map { it.torrentHash },
                episodeIds = rows.mapNotNull { it.episodeId },
            )
        }
            .map { }
            .onFailure { logger.error(it) { "collection: cannot delete history of title $titleId" } }
    }

    private fun start(
        titleId: Long,
        latest: WatchProgressRecord,
        restartFromBeginning: Boolean,
    ): CollectionPlayOutcome = runCatching {
        playbackPort.play(
            PlaybackRequest(
                torrentHash = latest.torrentHash,
                filePath = latest.filePath,
                fileIndex = latest.fileIndex,
                fallbackFile = TorrentFile(latest.fileIndex, latest.filePath),
                titleId = titleId,
                restartFromBeginning = restartFromBeginning,
            ),
        )
        CollectionPlayOutcome.STARTED
    }.onFailure {
        logger.error(it) { "collection: cannot start playback of title $titleId" }
    }.getOrDefault(CollectionPlayOutcome.FAILED)

    private fun unavailable(titleId: Long): CollectionPlayOutcome {
        logger.warn { "collection: cannot play title $titleId: TorrServer is unavailable" }
        return CollectionPlayOutcome.UNAVAILABLE
    }

    private fun missingHistory(titleId: Long): CollectionPlayOutcome {
        logger.warn { "collection: cannot play title $titleId: history is empty" }
        return CollectionPlayOutcome.NO_HISTORY
    }
}
