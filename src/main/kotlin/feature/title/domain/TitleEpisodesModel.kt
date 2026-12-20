package com.github.korurg.feature.title.domain

/** The whole series block of a title card. */
data class TitleEpisodesModel(
    /** Seasons. */
    val seasons: List<TitleSeasonRow>,
    /** The row the Watch button resumes. */
    val continueWatching: TitleEpisodeRow?,
    /** First numbered episode not watched to the end, across every catalog season. */
    val upNext: TitleEpisodeRow? = null,
) {
    /** Whether series. */
    val isSeries: Boolean get() = seasons.isNotEmpty()

    /** Total episodes. */
    val totalEpisodes: Int get() = seasons.sumOf { it.knownEpisodes }

    /** Available episodes. */
    val availableEpisodes: Int get() = seasons.sumOf { it.availableEpisodes }

    companion object {
        /** Empty. */
        val EMPTY = TitleEpisodesModel(seasons = emptyList(), continueWatching = null, upNext = null)
    }
}
