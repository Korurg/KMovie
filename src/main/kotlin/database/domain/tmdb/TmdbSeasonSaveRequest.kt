package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.language.Language

/** A season to save for a TMDB title, together with one language of its text. */
data class TmdbSeasonSaveRequest(
    /** Season number. */
    val seasonNumber: Int,
    /** TMDB season identifier. */
    val tmdbSeasonId: Long? = null,
    /** Episode count. */
    val episodeCount: Int = 0,
    /** Air date. */
    val airDate: String? = null,
    /** TMDB poster path. */
    val posterPath: String? = null,
    /** Language of [name] and [overview]. */
    val language: Language,
    /** Localized name. */
    val name: String,
    /** Localized overview. */
    val overview: String? = null,
)
