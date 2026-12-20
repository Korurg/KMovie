package com.github.korurg.feature.search.domain

/** Result of splitting a release name into a title and a year. */
data class SearchParsedReleaseTitle(
    /** Localized or primary name. */
    val name: String?,
    /** Original name, when the release carries a second slot. */
    val originalName: String?,
    /** Release year. */
    val year: Int?,
)
