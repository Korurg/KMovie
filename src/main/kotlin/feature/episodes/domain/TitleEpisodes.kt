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
    val seasons: List<SeasonRow>,
    val continueWatching: EpisodeRow?,
) {
    val isSeries: Boolean get() = seasons.isNotEmpty()

    val totalEpisodes: Int get() = seasons.sumOf { it.knownEpisodes }

    val availableEpisodes: Int get() = seasons.sumOf { it.availableEpisodes }

    companion object {
        val EMPTY = TitleEpisodes(seasons = emptyList(), continueWatching = null)
    }
}
