package com.github.korurg.feature.collection.domain

import com.github.korurg.shared.media.MediaType
import com.github.korurg.shared.status.TitleStatus

/**
 * Pure rules that derive a collection status from viewing history.
 *
 * Used for one-time initialization of history rows that predate stored statuses and
 * for recalculating the status when playback finishes or an episode is completed.
 * A title that was never started has no status; a completed series with a known
 * ongoing TMDB status awaits continuation, while an ended, unknown or catalog-less
 * series is watched.
 */
object CollectionStatusRules {

    /**
     * Status for [signal], or `null` when the title has no playback history yet.
     *
     * `completed` wins over `started`, so a finished row without a separate start
     * marker still gets its finished status.
     */
    fun statusOf(signal: CollectionTitleSignal): TitleStatus? {
        if (!signal.started && !signal.completed) return null
        return when (signal.mediaType) {
            MediaType.MOVIE -> if (signal.completed) TitleStatus.WATCHED else TitleStatus.WATCHING
            MediaType.TV -> seriesStatus(signal)
        }
    }

    /**
     * Signal of a started series from its stored episodes, watched episode ids and
     * whether all known history rows finished.
     *
     * Without stored episode rows, [historyFinished] is the fallback: all finished
     * history marks a series completed, unfinished history keeps it watching.
     */
    fun seriesSignal(
        episodeIds: Collection<Long>,
        watchedEpisodeIds: Set<Long>,
        historyFinished: Boolean,
        hasTmdbEpisodes: Boolean,
        tmdbEnded: Boolean?,
    ): CollectionTitleSignal = CollectionTitleSignal(
        mediaType = MediaType.TV,
        started = true,
        completed = if (episodeIds.isEmpty()) historyFinished else episodeIds.all { it in watchedEpisodeIds },
        hasTmdbEpisodes = hasTmdbEpisodes,
        tmdbEnded = tmdbEnded,
    )

    private fun seriesStatus(signal: CollectionTitleSignal): TitleStatus = when {
        signal.completed && signal.hasTmdbEpisodes && signal.tmdbEnded == false -> TitleStatus.AWAITING
        signal.completed -> TitleStatus.WATCHED
        else -> TitleStatus.WATCHING
    }
}
