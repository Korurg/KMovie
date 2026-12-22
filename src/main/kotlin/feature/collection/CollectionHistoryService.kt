package com.github.korurg.feature.collection

import com.github.korurg.database.ReleaseTorrentRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.WatchProgressRecord
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolves watch history rows to the titles they belong to.
 *
 * An episode row belongs to its owning title; a row without an episode (a film or
 * legacy history) is followed through its torrent's release links.
 */
internal class CollectionHistoryService(
    private val titles: TitleRepository,
    private val links: TitleLinksRepository,
    private val releases: ReleaseTorrentRepository,
    private val progress: WatchProgressRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Watch history grouped by owning title, most recent rows first. */
    suspend fun loadByTitle(): Map<Long, List<WatchProgressRecord>> = withContext(ioDispatcher) {
        historyByTitle(progress.history(limit = Int.MAX_VALUE))
    }

    private fun historyByTitle(history: List<WatchProgressRecord>): Map<Long, List<WatchProgressRecord>> {
        if (history.isEmpty()) return emptyMap()
        val episodeIds = history.mapNotNull { it.episodeId }.distinct()
        val titleByEpisode = titles.titleIdsOfEpisodes(episodeIds)
        val unresolvedHashes = history
            .filter { row -> row.episodeId?.let(titleByEpisode::get) == null }
            .map { it.torrentHash }
            .distinct()
        val titleByHash = titleIdsByHashes(unresolvedHashes)
        return history.mapNotNull { row ->
            val titleId = row.episodeId?.let(titleByEpisode::get) ?: titleByHash[row.torrentHash.lowercase()]
            titleId?.let { it to row }
        }.groupBy({ it.first }, { it.second })
    }

    private fun titleIdsByHashes(hashes: Collection<String>): Map<String, Long> {
        if (hashes.isEmpty()) return emptyMap()
        val releasesByHash = releases.releasesByHashes(hashes)
        val releaseIds = releasesByHash.values.flatten().map { it.id }
        val titleByReleaseId = links.titlesByReleaseIds(releaseIds)
        return releasesByHash.mapNotNull { (hash, releases) ->
            val title = releases.firstNotNullOfOrNull { titleByReleaseId[it.id] }
            title?.let { hash to it.id }
        }.toMap()
    }
}
