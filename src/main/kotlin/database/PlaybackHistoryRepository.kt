package com.github.korurg.database

import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import org.babyfish.jimmer.sql.kt.KSqlClient

/**
 * The single owner of the watch history → episode/torrent → release → title chain.
 *
 * Collections, continue watching, title cards and playback wiring ask this repository
 * for history grouped or scoped by title and for the title behind a torrent or file,
 * so every caller follows the same fallback rules and queries the chain in one place.
 */
class PlaybackHistoryRepository(sql: KSqlClient) {
    private val titles = TitleRepository(sql)
    private val links = TitleLinksRepository(sql)
    private val releases = ReleaseTorrentRepository(sql)
    private val progress = WatchProgressRepository(sql)
    private val episodes = EpisodeRepository(sql)
    private val collection = CollectionRepository(sql)

    /** One recent history page, most recent first. */
    fun recentHistory(limit: Int): List<WatchProgressRecord> = progress.history(limit = limit)

    /** Whole watch history grouped by owning title, most recent rows first. */
    fun historyByTitle(): Map<Long, List<WatchProgressRecord>> {
        val history = progress.history(limit = Int.MAX_VALUE)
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

    /** Watch history rows that belong to [titleId], most recent first. */
    fun historyOfTitle(titleId: Long): List<WatchProgressRecord> {
        val episodesOfTitle = collection.episodesByTitleIds(listOf(titleId))[titleId].orEmpty()
        val episodeRows = progress.byEpisodes(episodesOfTitle.map { it.id }).values.flatten()
        val releaseIds = links.releaseIdsOf(listOf(titleId))[titleId].orEmpty()
        val hashes = releases.hashesForReleases(releaseIds)
        val hashRows = progress.byHashes(hashes).values.flatten()
        val candidates = (episodeRows + hashRows).distinctBy { it.torrentHash to it.filePath }
        if (candidates.isEmpty()) return emptyList()
        val episodeIds = candidates.mapNotNull { it.episodeId }.distinct()
        val titleByEpisode = titles.titleIdsOfEpisodes(episodeIds)
        val unresolvedHashes = candidates
            .filter { row -> row.episodeId?.let(titleByEpisode::get) == null }
            .map { it.torrentHash }
            .distinct()
        val titleByHash = titleIdsByHashes(unresolvedHashes)
        return candidates
            .filter { row ->
                val owner = row.episodeId?.let(titleByEpisode::get) ?: titleByHash[row.torrentHash.lowercase()]
                owner == titleId
            }
            .sortedByDescending { it.lastWatchedAt }
    }

    /** Latest watched row of [titleId], or `null` when it has no history. */
    fun latestHistory(titleId: Long): WatchProgressRecord? = historyOfTitle(titleId).maxByOrNull { it.lastWatchedAt }

    /** The title behind [torrentHash], resolved through its release links. */
    fun titleOfHash(torrentHash: String): TitleRecord? = titlesByHashes(listOf(torrentHash))[torrentHash.lowercase()]

    /** Titles behind the given torrent hashes, keyed by lowercase hash. */
    fun titlesByHashes(hashes: Collection<String>): Map<String, TitleRecord> {
        val titleIdsByHash = titleIdsByHashes(hashes)
        if (titleIdsByHash.isEmpty()) return emptyMap()
        val records = titles.titlesByIds(titleIdsByHash.values.distinct())
        return titleIdsByHash.mapNotNull { (hash, titleId) ->
            records[titleId]?.let { title -> hash to title }
        }.toMap()
    }

    /** The title a playback file belongs to: its mapped episode first, then its torrent hash. */
    fun titleOfFile(torrentHash: String, filePath: String): TitleRecord? {
        val hash = torrentHash.lowercase()
        val episodeId = episodes.fileMapping(hash, filePath)?.episodeId
        if (episodeId != null) {
            val titleId = titles.titleIdsOfEpisodes(listOf(episodeId))[episodeId]
            if (titleId != null) return titles.titleById(titleId)
        }
        return titleOfHash(hash)
    }

    private fun titleIdsByHashes(hashes: Collection<String>): Map<String, Long> {
        if (hashes.isEmpty()) return emptyMap()
        val releasesByHash = releases.releasesByHashes(hashes)
        val releaseIds = releasesByHash.values.flatten().map { it.id }
        val titleByReleaseId = links.titlesByReleaseIds(releaseIds)
        return releasesByHash.mapNotNull { (hash, releaseList) ->
            val title = releaseList.firstNotNullOfOrNull { titleByReleaseId[it.id] }
            title?.let { hash to it.id }
        }.toMap()
    }
}
