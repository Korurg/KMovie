package com.github.korurg.database.mapper

import com.github.korurg.database.domain.application.TitleRecord
import com.github.korurg.database.domain.application.TitleTextRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslationRecord
import com.github.korurg.database.entity.application.Title
import com.github.korurg.database.entity.application.TitleOrigin
import com.github.korurg.database.entity.tmdb.TmdbTitle
import com.github.korurg.database.entity.tmdb.TmdbTitleTranslation

private const val YEAR_LENGTH = 4

/**
 * Converts the Jimmer entities into the records a feature receives.
 *
 * Entities stay inside `database`; every public repository method hands out records,
 * so a schema change cannot ripple through screens and the generated drafts do not
 * become an accidental API.
 */
internal fun Title.toRecord(tmdbTitle: TmdbTitle?): TitleRecord = TitleRecord(
    id = id,
    mediaType = mediaType,
    releaseYear = tmdbTitle?.releaseYear() ?: releaseYear,
    posterPath = tmdbTitle?.posterPath,
    backdropPath = tmdbTitle?.backdropPath,
    voteAverage = tmdbTitle?.voteAverage,
    releaseBorn = origin == TitleOrigin.RELEASE,
)

internal fun TmdbTitle.releaseYear(): Int? = (releaseDate ?: firstAirDate)?.take(YEAR_LENGTH)?.toIntOrNull()

internal fun TmdbTitleTranslation.toTitleTextRecord(): TitleTextRecord = TitleTextRecord(
    language = language,
    name = title,
    originalTitle = originalTitle,
    overview = overview,
)

internal fun TmdbTitleTranslationRecord.toTitleTextRecord(): TitleTextRecord = TitleTextRecord(
    language = language,
    name = title,
    originalTitle = originalTitle,
    overview = overview,
)
