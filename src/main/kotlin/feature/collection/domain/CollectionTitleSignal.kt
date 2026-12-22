package com.github.korurg.feature.collection.domain

import com.github.korurg.shared.media.MediaType

/**
 * What is known about a title's viewing state, before a collection status is picked.
 *
 * [completed] means a film was watched to the end, or all episodes known to TMDB (or
 * all stored episodes when TMDB episodes are absent) were watched to the end.
 * [tmdbEnded] is `true` for an ended or canceled series, `false` for an ongoing one
 * and `null` when TMDB says nothing about it.
 */
data class CollectionTitleSignal(
    /** Film or series. */
    val mediaType: MediaType,
    /** Whether any playback session or watch progress exists. */
    val started: Boolean,
    /** Whether the title is watched to the end as described above. */
    val completed: Boolean,
    /** Whether TMDB episodes define the series catalog. */
    val hasTmdbEpisodes: Boolean = false,
    /** Whether TMDB reports the series as ended or canceled; `null` when unknown. */
    val tmdbEnded: Boolean? = null,
)
