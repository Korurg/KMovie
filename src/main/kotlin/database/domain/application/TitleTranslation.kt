package com.github.korurg.database.domain.application

import com.github.korurg.shared.language.Language

/**
 * One language's name and description of a title, as it is written to the store.
 *
 * A value, not an entity: it describes what to save for one language, so the same
 * title can be stored in several languages without passing half-filled rows around.
 */
data class TitleTranslation(
    /** Language. */
    val language: Language,
    /** Title. */
    val title: String,
    /** Original title. */
    val originalTitle: String?,
    /** Overview text. */
    val overview: String?,
)
