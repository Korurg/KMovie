package com.github.korurg.database.domain.tmdb

/** A production country of a TMDB title. */
data class TmdbCountryRecord(
    /** ISO 3166-1 country code. */
    val isoCode: String,
    /** Name. */
    val name: String,
)
