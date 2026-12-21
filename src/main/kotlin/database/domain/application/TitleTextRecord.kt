package com.github.korurg.database.domain.application

import com.github.korurg.shared.language.Language

/** One language's name and description of a title. */
data class TitleTextRecord(
    /** Language. */
    val language: Language,
    /** Name. */
    val name: String,
    /** Original title. */
    val originalTitle: String?,
    /** Overview text. */
    val overview: String?,
)
