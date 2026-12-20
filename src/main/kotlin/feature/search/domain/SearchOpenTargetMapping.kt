package com.github.korurg.feature.search.domain

import com.github.korurg.shared.media.MediaType

/** Maps own search models to the shell's open-target contract. */
fun SearchSuggestion.toOpenTarget(): SearchOpenTarget.Tmdb = SearchOpenTarget.Tmdb(
    id = id,
    type = type,
    title = title,
    originalTitle = originalTitle,
    releaseYear = releaseYear,
)

/** Maps a release row to a title target, using the same parsing as the old card. */
fun SearchRelease.toOpenTarget(): SearchOpenTarget.Release {
    val parsed = SearchReleaseTitleParser.parse(title)
    return SearchOpenTarget.Release(
        name = parsed.name ?: title.orEmpty(),
        originalName = parsed.originalName,
        year = parsed.year ?: releaseYear,
        type = mediaType,
    )
}

private const val CATEGORY_GROUP_DIVISOR = 1000
private const val CATEGORY_TV = 5

/** Media type derived from the Torznab category group. */
val SearchRelease.mediaType: MediaType
    get() = if (categories.firstOrNull()?.toIntOrNull()?.div(CATEGORY_GROUP_DIVISOR) == CATEGORY_TV) {
        MediaType.TV
    } else {
        MediaType.MOVIE
    }
