package com.github.korurg.feature.episodes.domain

/**
 * One season of the series block: its episodes in order, and the season header.
 *
 * [knownEpisodes] is what TMDB says the season has and [availableEpisodes] is what the
 * library can play, so the chip reads `4/10` without the screen counting anything.
 * Without TMDB the two are equal and the count is simply the number of files found.
 */
data class SeasonRow(
    /** Season. */
    val season: Int,
    /** Name. */
    val name: String?,
    /** Air year. */
    val airYear: Int?,
    /** Episodes. */
    val episodes: List<EpisodeRow>,
    val knownEpisodes: Int,
    val availableEpisodes: Int,
) {
    /** Watched episodes. */
    val watchedEpisodes: Int get() = episodes.count { it.progress?.watchedToEnd == true }
}
