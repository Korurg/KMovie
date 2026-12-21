package com.github.korurg.database.domain.tmdb

/** A production company of a TMDB title. */
data class TmdbCompanyRecord(
    /** TMDB company identifier. */
    val companyId: Long,
    /** Name. */
    val name: String,
    /** TMDB logo path. */
    val logoPath: String?,
    /** Origin country code. */
    val originCountry: String?,
)
