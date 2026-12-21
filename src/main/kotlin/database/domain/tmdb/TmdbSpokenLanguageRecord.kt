package com.github.korurg.database.domain.tmdb

/** A spoken language of a TMDB title. */
data class TmdbSpokenLanguageRecord(
    /** ISO 639-1 language code. */
    val isoCode: String,
    /** Name. */
    val name: String,
)
