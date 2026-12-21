package com.github.korurg.database.domain.tmdb

/** The ordered relation lists of a TMDB title. */
data class TmdbTitleRelations(
    /** Cast in billing order. */
    val cast: List<TmdbCastRecord> = emptyList(),
    /** Crew members. */
    val crew: List<TmdbCrewRecord> = emptyList(),
    /** Production countries in response order. */
    val countries: List<TmdbCountryRecord> = emptyList(),
    /** Production companies in response order. */
    val companies: List<TmdbCompanyRecord> = emptyList(),
    /** Spoken languages in response order. */
    val spokenLanguages: List<TmdbSpokenLanguageRecord> = emptyList(),
)
