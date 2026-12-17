package com.github.korurg.feature.playback

import com.github.korurg.database.WatchProgressRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resume points for the players on screen, not the raw history table.
 *
 * The torrents screen needs "where did I stop in this file", not the entity; going
 * through this service keeps the screen off `database` and keeps the query shape in
 * one place if the history model changes.
 */
class ResumePoints(
    private val progress: WatchProgressRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * Stored positions of [torrentHashes], keyed by hash and then by file path.
     *
     * A failing read answers no points: the card then simply shows no progress bar.
     */
    suspend fun byFilePath(torrentHashes: Collection<String>): Map<String, Map<String, Int>> =
        withContext(ioDispatcher) {
            runCatching {
                progress.byHashes(torrentHashes).mapValues { (_, rows) ->
                    rows.associate { it.filePath to it.positionSeconds }
                }
            }.getOrDefault(emptyMap())
        }
}
