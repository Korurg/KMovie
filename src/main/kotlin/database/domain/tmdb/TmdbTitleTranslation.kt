package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.language.Language

/** Text of a TMDB title to write for one language. */
data class TmdbTitleTranslation(
    /** Language. */
    val language: Language,
    /** Localized title. */
    val title: String,
    /** Original title. */
    val originalTitle: String? = null,
    /** Overview text. */
    val overview: String? = null,
    /** Tagline. */
    val tagline: String? = null,
)
