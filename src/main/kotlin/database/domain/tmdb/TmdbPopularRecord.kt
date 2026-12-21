package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

/** One row of a popular list, with the TMDB title data needed to show its card. */
data class TmdbPopularRecord(
    /** Identifier of the `tmdb_title` row. */
    val titleId: Long,
    /** Media type of the list. */
    val media: MediaType,
    /** Language of the list. */
    val language: Language,
    /** Zero-based position in the list. */
    val position: Int,
    /** When the list was fetched. */
    val fetchedAt: Long,
    /** The title row. */
    val title: TmdbTitleRecord,
    /** Localized text in [language], falling back to the default language. */
    val translation: TmdbTitleTranslationRecord?,
    /** TMDB genre ids of the title. */
    val genreIds: List<Int>,
)
