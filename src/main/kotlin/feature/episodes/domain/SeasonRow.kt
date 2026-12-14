package com.github.korurg.feature.episodes.domain

/**
 * One season of the series block: its episodes in order, and the season header.
 *
 * [knownEpisodes] is what TMDB says the season has and [availableEpisodes] is what the
 * library can play, so the chip reads `4/10` without the screen counting anything.
 * Without TMDB the two are equal and the count is simply the number of files found.
 */
data class SeasonRow(
    val season: Int,
    val name: String?,
    val airYear: Int?,
    val episodes: List<EpisodeRow>,
    val knownEpisodes: Int,
    val availableEpisodes: Int,
) {
    val watchedEpisodes: Int get() = episodes.count { it.progress?.watchedToEnd == true }
}
