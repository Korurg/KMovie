package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.language.Language

/** An episode to save for a TMDB season, together with one language of its text. */
data class TmdbEpisodeSaveRequest(
    /** Episode number. */
    val episodeNumber: Int,
    /** TMDB episode identifier. */
    val tmdbEpisodeId: Long? = null,
    /** Air date. */
    val airDate: String? = null,
    /** Runtime minutes. */
    val runtimeMinutes: Int? = null,
    /** TMDB still path. */
    val stillPath: String? = null,
    /** Language of [name] and [overview]. */
    val language: Language,
    /** Localized name. */
    val name: String? = null,
    /** Localized overview. */
    val overview: String? = null,
)
