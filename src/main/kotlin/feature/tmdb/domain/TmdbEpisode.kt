package com.github.korurg.feature.tmdb.domain

/**
 * One episode as the catalog names it: season, number, name, air date and runtime.
 *
 * It is the catalog side of the series block; the file side comes from the torrent
 * names. An episode that only the catalog knows is still listed — without a play
 * button — which is the whole point of keeping the two apart.
 */
data class TmdbEpisode(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String?,
    val overview: String?,
    val airDate: String?,
    val runtimeMinutes: Int?,
    val stillPath: String?,
)
