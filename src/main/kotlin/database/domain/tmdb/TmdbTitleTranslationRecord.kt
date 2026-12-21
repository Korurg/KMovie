package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.language.Language

/** One language's text of a TMDB title. */
data class TmdbTitleTranslationRecord(
    /** Language. */
    val language: Language,
    /** Localized title. */
    val title: String,
    /** Original title. */
    val originalTitle: String?,
    /** Overview text. */
    val overview: String?,
    /** Tagline. */
    val tagline: String?,
)
