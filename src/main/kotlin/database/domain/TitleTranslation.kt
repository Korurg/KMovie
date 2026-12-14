package com.github.korurg.database.domain

import com.github.korurg.shared.language.Language

/**
 * One language's name and description of a title, as it is written to the store.
 *
 * A value, not an entity: it describes what to save for one language, so the same
 * title can be stored in several languages without passing half-filled rows around.
 */
data class TitleTranslation(
    val language: Language,
    val title: String,
    val originalTitle: String?,
    val overview: String?,
)
