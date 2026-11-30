package com.github.korurg.database.entity

import com.github.korurg.shared.language.Language

/**
 * One language's name and description of a title, as it is written to
 * [TmdbTitleTranslation].
 *
 * A value, not an entity: it describes what to store for one language, so the same
 * title can be saved in several languages without passing around half-filled rows.
 */
data class TitleTranslation(
    val language: Language,
    val title: String,
    val originalTitle: String?,
    val overview: String?,
)
