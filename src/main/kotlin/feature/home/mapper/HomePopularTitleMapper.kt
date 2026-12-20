package com.github.korurg.feature.home.mapper

import com.github.korurg.feature.home.domain.HomePopularTitle
import com.github.korurg.feature.tmdb.domain.TmdbTitle

/** Maps a TMDB list entry to the home rail card model. */
internal fun TmdbTitle.toHomePopularTitle(): HomePopularTitle = HomePopularTitle(
    id = id.value.toInt(),
    type = type,
    title = title,
    originalTitle = originalTitle,
    releaseYear = releaseYear,
    posterPath = posterPath,
    voteAverage = voteAverage,
)
