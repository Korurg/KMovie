package com.github.korurg.feature.tmdb.domain

import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType

/** Identifies the TMDB title whose stored details were refreshed. */
data class TmdbCatalogUpdate(
    /** Media type. */
    val type: MediaType,
    /** TMDB identifier. */
    val id: TmdbId,
) {
    /** Stable key shared with [TmdbTitleDetails.key]. */
    val key: String get() = "${type.apiValue}:${id.value}"
}
