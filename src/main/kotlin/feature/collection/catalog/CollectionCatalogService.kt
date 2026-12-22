package com.github.korurg.feature.collection.catalog

import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.PlaybackHistoryRepository
import com.github.korurg.database.TitleLinksRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.WatchProgressRepository
import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.database.domain.application.TitleTmdbInfoRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.collection.domain.CollectionStatusRules
import com.github.korurg.feature.collection.domain.CollectionTitleSignal
import com.github.korurg.feature.collection.mapper.collectionTitleSignal
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus

/**
 * Loads and writes the collection's database facts for one scenario at a time.
 *
 * A page snapshot loads titles, statuses, history, episodes, TMDB facts and translations
 * once and backfills legacy statuses from that same data. Playback and deletion ask the
 * shared playback history repository for only the requested title instead of scanning
 * every history row.
 */
internal class CollectionCatalogService(
    private val statuses: TitleStatusRepository,
    private val titles: TitleRepository,
    private val links: TitleLinksRepository,
    private val progress: WatchProgressRepository,
    private val collection: CollectionRepository,
    private val history: PlaybackHistoryRepository,
) {

    fun snapshot(): CollectionSnapshot {
        val historyByTitle = history.historyByTitle()
        val storedStatuses = statuses.all().associateByTo(mutableMapOf()) { it.titleId }
        val titleRecords = titles.titlesByIds(storedStatuses.keys + historyByTitle.keys)
        val episodesByTitle = collection.episodesByTitleIds(titleRecords.keys)
        val tmdbByTitle = collection.tmdbInfoByTitleIds(titleRecords.keys)
        backfillStatuses(storedStatuses, historyByTitle, titleRecords, episodesByTitle, tmdbByTitle)
        return CollectionSnapshot(
            titleRecords = titleRecords,
            history = historyByTitle,
            statuses = storedStatuses,
            episodesByTitle = episodesByTitle,
            tmdbByTitle = tmdbByTitle,
            translations = links.translations(titleRecords.keys),
        )
    }

    fun latestHistory(titleId: Long): WatchProgressRecord? = history.latestHistory(titleId)

    fun deleteHistory(titleId: Long): Int {
        val rows = history.historyOfTitle(titleId)
        return progress.delete(
            torrentHashes = rows.map { it.torrentHash },
            episodeIds = rows.mapNotNull { it.episodeId },
        )
    }

    fun titleById(titleId: Long): TitleRecord? = titles.titleById(titleId)

    fun statusOf(titleId: Long): TitleStatusRecord? = statuses.find(titleId)

    fun setStatus(titleId: Long, status: TitleStatus): TitleStatusRecord = statuses.setStatus(titleId, status)

    fun setFavorite(titleId: Long, favorite: Boolean): TitleStatusRecord? = statuses.setFavorite(titleId, favorite)

    fun settleSignal(titleId: Long, title: TitleRecord): CollectionTitleSignal = collectionTitleSignal(
        title = title,
        rows = history.historyOfTitle(titleId),
        episodes = if (title.mediaType == MediaType.TV) {
            collection.episodesByTitleIds(listOf(titleId))[titleId].orEmpty()
        } else {
            emptyList()
        },
        tmdbInfo = if (title.mediaType == MediaType.TV) {
            collection.tmdbInfoByTitleIds(listOf(titleId))[titleId]
        } else {
            null
        },
        playbackFinished = true,
    )

    private fun backfillStatuses(
        storedStatuses: MutableMap<Long, TitleStatusRecord>,
        history: Map<Long, List<WatchProgressRecord>>,
        titleRecords: Map<Long, TitleRecord>,
        episodesByTitle: Map<Long, List<TitleEpisodeRecord>>,
        tmdbByTitle: Map<Long, TitleTmdbInfoRecord>,
    ) {
        val missing = history.keys.filter { titleId ->
            titleId in titleRecords && storedStatuses[titleId]?.status == null
        }
        for (titleId in missing) {
            val signal = collectionTitleSignal(
                title = titleRecords.getValue(titleId),
                rows = history.getValue(titleId),
                episodes = episodesByTitle[titleId].orEmpty(),
                tmdbInfo = tmdbByTitle[titleId],
            )
            val status = CollectionStatusRules.statusOf(signal) ?: continue
            storedStatuses[titleId] = statuses.setStatusIfAbsent(titleId, status)
        }
    }
}
