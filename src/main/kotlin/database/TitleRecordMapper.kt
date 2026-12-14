package com.github.korurg.database

import com.github.korurg.database.domain.TitleRecord
import com.github.korurg.database.domain.TitleTextRecord
import com.github.korurg.database.entity.Title
import com.github.korurg.database.entity.TitleOrigin
import com.github.korurg.database.entity.TitleText

/**
 * Converts the Jimmer entity into the record a feature receives.
 *
 * Entities stay inside `database`; every public repository method hands out records,
 * so a schema change cannot ripple through screens and the generated drafts do not
 * become an accidental API.
 */
internal fun Title.toRecord(): TitleRecord = TitleRecord(
    id = id,
    mediaType = mediaType,
    releaseYear = releaseYear,
    posterPath = posterPath,
    backdropPath = backdropPath,
    voteAverage = voteAverage,
    releaseBorn = origin == TitleOrigin.RELEASE,
)

internal fun TitleText.toRecord(): TitleTextRecord = TitleTextRecord(
    language = language,
    name = name,
    originalTitle = originalTitle,
    overview = overview,
)
