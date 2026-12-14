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
