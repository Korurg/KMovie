package com.github.korurg.feature.jackett.domain

data class ParsedReleaseTitle(
    /** Name. */
    val name: String?,
    /** Original name. */
    val originalName: String?,
    /** Year. */
    val year: Int?,
)
