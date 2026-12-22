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

    private fun seriesStatus(signal: CollectionTitleSignal): TitleStatus = when {
        signal.completed && signal.hasTmdbEpisodes && signal.tmdbEnded == false -> TitleStatus.AWAITING
        signal.completed -> TitleStatus.WATCHED
        else -> TitleStatus.WATCHING
    }
}
