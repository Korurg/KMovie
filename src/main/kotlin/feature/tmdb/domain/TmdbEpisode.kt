package com.github.korurg.feature.tmdb.domain

/**
 * One episode as the catalog names it: season, number, name, air date and runtime.
 *
 * It is the catalog side of the series block; the file side comes from the torrent
 * names. An episode that only the catalog knows is still listed — without a play
 * button — which is the whole point of keeping the two apart.
 */
data class TmdbEpisode(
    /** Season number. */
    val seasonNumber: Int,
    /** Episode number. */
    val episodeNumber: Int,
    /** Name. */
    val name: String?,
    /** Overview text. */
    val overview: String?,
    /** Air date. */
    val airDate: String?,
    /** Runtime minutes. */
    val runtimeMinutes: Int?,
    /** Still path. */
    val stillPath: String?,
)
