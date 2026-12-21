package com.github.korurg.feature.tmdb.domain

/** A production company of a title. */
data class TmdbCompany(
    /** TMDB company identifier. */
    val companyId: Long,
    /** Name. */
    val name: String,
    /** TMDB logo path. */
    val logoPath: String?,
    /** Origin country code. */
    val originCountry: String?,
)
