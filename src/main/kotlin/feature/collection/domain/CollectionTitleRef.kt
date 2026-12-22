package com.github.korurg.feature.collection.domain

import com.github.korurg.shared.media.MediaType

/** What the shell needs to open a title card from a collection item. */
data class CollectionTitleRef(
    /** TMDB identifier when the title is linked; `null` for a release-born title. */
    val tmdbId: Long?,
    /** Localized title name. */
    val name: String,
    /** Release year. */
    val releaseYear: Int?,
    /** Film or series. */
    val mediaType: MediaType,
)
