package com.github.korurg.database.entity.application

/** Kind of a taste property: a TMDB [GENRE] or a common storytelling [ASPECT]. */
enum class TastePropertyKind {
    /** TMDB genre. */
    GENRE,

    /** Common storytelling aspect. */
    ASPECT,
}
