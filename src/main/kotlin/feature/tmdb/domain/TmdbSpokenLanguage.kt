package com.github.korurg.feature.tmdb.domain

/** A spoken language of a title. */
data class TmdbSpokenLanguage(
    /** ISO 639-1 language code. */
    val isoCode: String,
    /** Name. */
    val name: String,
)
