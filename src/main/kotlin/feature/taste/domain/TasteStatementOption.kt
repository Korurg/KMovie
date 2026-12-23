package com.github.korurg.feature.taste.domain

/**
 * A survey statement offered for picking.
 *
 * A statement without [genreKeys] is common for every title; otherwise it applies only
 * to a title carrying one of those `(media_type, tmdb_genre_id)` genres.
 */
data class TasteStatementOption(
    /** Statement identifier. */
    val statementId: Long,
    /** Measured property identifier. */
    val propertyId: Long,
    /** Genres the statement is limited to; empty means common. */
    val genreKeys: Set<TasteGenreKey> = emptySet(),
) {
    /** Whether the statement applies to every title. */
    val isCommon: Boolean get() = genreKeys.isEmpty()

    /** Whether this statement may be shown for [candidate]. */
    fun appliesTo(candidate: TasteCandidate): Boolean = isCommon || genreKeys.any { key ->
        key.mediaType == candidate.mediaType && key.tmdbGenreId in candidate.genres
    }
}
