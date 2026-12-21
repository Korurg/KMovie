package com.github.korurg.feature.tmdb.domain

/** A production country as TMDB names it. */
data class TmdbCountry(
    /** ISO 3166-1 country code. */
    val isoCode: String,
    /** Name. */
    val name: String,
)
