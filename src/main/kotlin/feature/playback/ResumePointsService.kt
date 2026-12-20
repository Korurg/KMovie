package com.github.korurg.feature.playback

import com.github.korurg.database.WatchProgressRepository
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val logger = KotlinLogging.logger {}

/**
 * Resume points for the players on screen, not the raw history table.
 *
 * The torrents screen needs "where did I stop in this file", not the entity; going
 * through this service keeps the screen off `database` and keeps the query shape in
 * one place if the history model changes.
 */
class ResumePointsService(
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
            }.onFailure { logger.error(it) { "database: cannot read resume points" } }
                .getOrDefault(emptyMap())
        }
}
