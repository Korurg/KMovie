package com.github.korurg.feature.collection.mapper

import com.github.korurg.database.domain.application.TitleEpisodeRecord
import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleTmdbInfoRecord
import com.github.korurg.database.domain.application.WatchProgressRecord
import com.github.korurg.feature.collection.domain.CollectionStatusRules
import com.github.korurg.feature.collection.domain.CollectionTitleSignal
import com.github.korurg.shared.media.MediaType

/**
 * Builds the collection status signal from one snapshot of a title's history and catalog.
 *
 * Stored history derives completion from its rows; a playback finish event is itself a
 * completion marker, so a title that was finished now is complete even when no row was
 * written. The TMDB status check lives here so history backfill and playback settlement
 * classify an ended series the same way.
 */
internal fun collectionTitleSignal(
    title: TitleRecord,
    rows: List<WatchProgressRecord>,
    episodes: List<TitleEpisodeRecord>,
    tmdbInfo: TitleTmdbInfoRecord?,
    playbackFinished: Boolean = false,
): CollectionTitleSignal = when (title.mediaType) {
    MediaType.MOVIE -> CollectionTitleSignal(
        mediaType = MediaType.MOVIE,
        started = playbackFinished || rows.isNotEmpty(),
        completed = playbackFinished || rows.any { it.finished },
    )

    MediaType.TV -> {
        val numberedEpisodes = episodes.filter { it.episodeNumber != null }
        val watched = rows.asSequence().filter { it.finished }.mapNotNull { it.episodeId }.toSet()
        CollectionStatusRules.seriesSignal(
            episodeIds = numberedEpisodes.map { it.id },
            watchedEpisodeIds = watched,
            historyFinished = playbackFinished || (rows.isNotEmpty() && rows.all { it.finished }),
            hasTmdbEpisodes = tmdbInfo != null && numberedEpisodes.isNotEmpty(),
            tmdbEnded = tmdbInfo?.status?.let(::isEndedSeriesStatus),
        )
    }
}

private fun isEndedSeriesStatus(status: String): Boolean =
    status.equals(STATUS_ENDED, ignoreCase = true) || status.equals(STATUS_CANCELED, ignoreCase = true)

private const val STATUS_ENDED = "Ended"
private const val STATUS_CANCELED = "Canceled"
