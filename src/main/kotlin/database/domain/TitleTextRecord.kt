package com.github.korurg.database.domain

import com.github.korurg.shared.language.Language

/** One language's name and description of a title. */
data class TitleTextRecord(
    val language: Language,
    val name: String,
    val originalTitle: String?,
    val overview: String?,
)
