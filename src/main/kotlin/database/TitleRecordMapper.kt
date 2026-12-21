package com.github.korurg.database

import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.TitleTextRecord
import com.github.korurg.database.domain.TmdbTitleTranslationRecord
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleOrigin
import com.github.korurg.database.entity.TmdbTitle
import com.github.korurg.database.entity.TmdbTitleTranslation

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
