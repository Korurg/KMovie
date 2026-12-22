package com.github.korurg.feature.collection

import com.github.korurg.database.CollectionRepository
import com.github.korurg.database.TitleRepository
import com.github.korurg.database.TitleStatusRepository
import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleStatusRecord
import com.github.korurg.database.domain.application.TitleTmdbInfoRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.collection.domain.CollectionStatusRules
import com.github.korurg.feature.collection.domain.CollectionTitleSignal
import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Initializes collection statuses for history that predates stored statuses.
 *
 * A title with history and no stored status receives its status from
 * [CollectionStatusRules] once and it is saved; after that the stored status is
 * authoritative and manual choices are not overwritten by old history.
 */
internal class CollectionBackfillService(
    private val statuses: TitleStatusRepository,
    private val titles: TitleRepository,
    private val collection: CollectionRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** Stored statuses after saving initial statuses for legacy history titles. */
    suspend fun initialize(history: Map<Long, List<WatchProgressRecord>>): Map<Long, TitleStatusRecord> =
        withContext(ioDispatcher) {
            val stored = statuses.all().associateBy { it.titleId }
            val result = stored.toMutableMap()
            val missing = history.keys.filter { stored[it]?.status == null }
            if (missing.isNotEmpty()) backfill(missing, history, result)
            result
        }

    private fun backfill(
        titleIds: List<Long>,
        history: Map<Long, List<WatchProgressRecord>>,
        result: MutableMap<Long, TitleStatusRecord>,
    ) {
        val titleRecords = titles.titlesByIds(titleIds)
        val episodesByTitle = collection.episodesByTitleIds(titleRecords.keys)
        val tmdbByTitle = collection.tmdbInfoByTitleIds(titleRecords.keys)
        for (titleId in titleIds) {
            val title = titleRecords[titleId] ?: continue
            val status = initialStatus(
                title = title,
                rows = history.getValue(titleId),
                episodes = episodesByTitle[titleId].orEmpty(),
                tmdbInfo = tmdbByTitle[titleId],
            )
            if (status != null) result[titleId] = statuses.setStatusIfAbsent(titleId, status)
        }
    }

    private fun initialStatus(
        title: TitleRecord,
        rows: List<WatchProgressRecord>,
        episodes: List<TitleEpisodeRecord>,
        tmdbInfo: TitleTmdbInfoRecord?,
    ): TitleStatus? {
        val signal = when (title.mediaType) {
            MediaType.MOVIE -> CollectionTitleSignal(
                mediaType = MediaType.MOVIE,
                started = rows.isNotEmpty(),
                completed = rows.any { it.finished },
            )

            MediaType.TV -> {
                val storedEpisodes = episodes.filter { it.episodeNumber != null }
                val watched = rows.asSequence().filter { it.finished }.mapNotNull { it.episodeId }.toSet()
                CollectionStatusRules.seriesSignal(
                    episodeIds = storedEpisodes.map { it.id },
                    watchedEpisodeIds = watched,
                    historyFinished = rows.isNotEmpty() && rows.all { it.finished },
                    hasTmdbEpisodes = tmdbInfo != null && storedEpisodes.isNotEmpty(),
                    tmdbEnded = tmdbInfo?.status?.let(::isEndedStatus),
                )
            }
        }
        return CollectionStatusRules.statusOf(signal)
    }

    private fun isEndedStatus(status: String): Boolean =
        status.equals(STATUS_ENDED, ignoreCase = true) || status.equals(STATUS_CANCELED, ignoreCase = true)

    private companion object {
        const val STATUS_ENDED = "Ended"
        const val STATUS_CANCELED = "Canceled"
    }
}
