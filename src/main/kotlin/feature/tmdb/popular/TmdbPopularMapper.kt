package com.github.korurg.feature.tmdb.popular

import com.github.korurg.database.domain.tmdb.TmdbPopularRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

private const val YEAR_LENGTH = 4

/**
 * A popular response carries the release year, while the title table stores full
 * dates. A summary therefore saves the year as a four-digit date; a later details
 * fetch replaces it with the exact date.
 */
internal fun TmdbTitle.toSaveRequest(language: Language): TmdbTitleSaveRequest {
    val year = releaseYear?.toString()
    return TmdbTitleSaveRequest(
        mediaType = type,
        tmdbId = id.value,
        translation = TmdbTitleTranslation(
            language = language,
            title = title,
            originalTitle = originalTitle,
            overview = overview.takeIf { it.isNotBlank() },
        ),
        genreIds = genreIds,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = year?.takeIf { type == MediaType.MOVIE },
        firstAirDate = year?.takeIf { type == MediaType.TV },
        voteAverage = voteAverage,
        voteCount = voteCount,
    )
}

internal fun TmdbPopularRecord.toTmdbTitle(): TmdbTitle {
    val date = title.releaseDate ?: title.firstAirDate
    return TmdbTitle(
        id = TmdbId.of(title.tmdbId),
        type = title.mediaType,
        title = translation?.title.orEmpty(),
        originalTitle = translation?.originalTitle,
        overview = translation?.overview.orEmpty(),
        posterPath = title.posterPath,
        backdropPath = title.backdropPath,
        releaseYear = date?.take(YEAR_LENGTH)?.toIntOrNull(),
        voteAverage = title.voteAverage ?: 0.0,
        voteCount = title.voteCount ?: 0,
        genreIds = genreIds,
    )
}
