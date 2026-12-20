package com.github.korurg.feature.search.mapper

import com.github.korurg.feature.search.domain.SearchSuggestion
import com.github.korurg.feature.tmdb.domain.TmdbTitle

/** Maps a TMDB title into the search feature's suggestion model. */
fun TmdbTitle.toSearchSuggestion(): SearchSuggestion = SearchSuggestion(
    id = id.value.toInt(),
    type = type,
    title = title,
    originalTitle = originalTitle,
    overview = overview,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseYear = releaseYear,
    voteAverage = voteAverage,
    voteCount = voteCount,
    genreIds = genreIds,
)
