package com.github.korurg.feature.episodes.domain

/**
 * The whole series block of a title card.
 *
 * [continueWatching] is the row the Watch button resumes: the first started episode
 * that is not finished, else the first available one that is not finished either.
 * A finished row stays in its season with its own playhead, so it can still be
 * finished from there. It is null for a film, for a title with no episodes and for a
 * series with no files at all.
 */
data class TitleEpisodes(
    /** Seasons. */
    val seasons: List<SeasonRow>,
    val continueWatching: EpisodeRow?,
    /**
     * First numbered episode not watched to the end, across every catalog season —
     * including a season the library does not hold yet. This is what makes a finished
     * season 1 continue at season 2 instead of re-watching the first available episode.
     */
    val upNext: EpisodeRow? = null,
) {
    /** Whether series. */
    val isSeries: Boolean get() = seasons.isNotEmpty()

    /** Total episodes. */
    val totalEpisodes: Int get() = seasons.sumOf { it.knownEpisodes }

    /** Available episodes. */
    val availableEpisodes: Int get() = seasons.sumOf { it.availableEpisodes }

    companion object {
        /** Empty. */
        val EMPTY = TitleEpisodes(seasons = emptyList(), continueWatching = null, upNext = null)
    }
}
