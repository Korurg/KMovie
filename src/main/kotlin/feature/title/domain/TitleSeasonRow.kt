package com.github.korurg.feature.title.domain

/** One season of the series block: its episodes in order and the season header. */
data class TitleSeasonRow(
    /** Season. */
    val season: Int,
    /** Name. */
    val name: String?,
    /** Air year. */
    val airYear: Int?,
    /** Episodes. */
    val episodes: List<TitleEpisodeRow>,
    /** Episodes the catalog knows. */
    val knownEpisodes: Int,
    /** Episodes a torrent can play. */
    val availableEpisodes: Int,
) {
    /** Watched episodes. */
    val watchedEpisodes: Int get() = episodes.count { it.progress?.watchedToEnd == true }
}
