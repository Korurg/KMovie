package com.github.korurg.database

import com.github.korurg.database.domain.TitleSaveRequest
import com.github.korurg.database.domain.TitleTranslation
import com.github.korurg.database.domain.TmdbTitleSaveRequest
import com.github.korurg.database.domain.TmdbTitleTranslation

internal fun TitleSaveRequest.toTmdbSaveRequest(releaseDate: String?, firstAirDate: String?): TmdbTitleSaveRequest =
    TmdbTitleSaveRequest(
        mediaType = mediaType,
        tmdbId = tmdbId,
        translation = translation.toTmdbTranslation(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        firstAirDate = firstAirDate,
        voteAverage = voteAverage,
    )

internal fun TitleTranslation.toTmdbTranslation(): TmdbTitleTranslation = TmdbTitleTranslation(
    language = language,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
)
