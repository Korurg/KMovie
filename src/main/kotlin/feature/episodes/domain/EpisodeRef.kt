package com.github.korurg.feature.episodes.domain

/**
 * Season and episode of one row of the series block, as the card identifies it.
 *
 * [episode] is null for a file that holds the whole season, and [episodeEnd] closes a
 * range such as `S02E01-E02.mkv`. The reference is what a play request carries, so the
 * right file of a pack is picked before playback starts.
 */
data class EpisodeRef(
    /** Season. */
    val season: Int,
    val episode: Int?,
    val episodeEnd: Int? = null,
) {
    /** Whether season pack. */
    val isSeasonPack: Boolean get() = episode == null
}
