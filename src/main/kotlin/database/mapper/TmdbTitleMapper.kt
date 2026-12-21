package com.github.korurg.database.mapper

import com.github.korurg.database.domain.tmdb.TmdbTitleRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslationRecord
import com.github.korurg.database.entity.tmdb.TmdbTitle
import com.github.korurg.database.entity.tmdb.TmdbTitleTranslation

internal fun TmdbTitle.toRecord(): TmdbTitleRecord = TmdbTitleRecord(
    id = id,
    tmdbId = tmdbId,
    mediaType = mediaType,
    originalLanguage = originalLanguage,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate,
    firstAirDate = firstAirDate,
    lastAirDate = lastAirDate,
    status = status,
    runtimeMinutes = runtimeMinutes,
    episodeRunTimeMinutes = episodeRunTimeMinutes,
    numberOfSeasons = numberOfSeasons,
    numberOfEpisodes = numberOfEpisodes,
    homepage = homepage,
    imdbId = imdbId,
    tvdbId = tvdbId,
    budget = budget,
    revenue = revenue,
    voteAverage = voteAverage,
    voteCount = voteCount,
    popularity = popularity,
    adult = adult,
    detailsFetchedAt = detailsFetchedAt,
    updatedAt = updatedAt,
)

internal fun TmdbTitleTranslation.toRecord(): TmdbTitleTranslationRecord = TmdbTitleTranslationRecord(
    language = language,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    tagline = tagline,
)
