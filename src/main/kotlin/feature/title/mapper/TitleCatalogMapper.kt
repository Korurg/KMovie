package com.github.korurg.feature.title.mapper

import com.github.korurg.feature.title.domain.TitleCatalog
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails

/** Catalog seasons of the loaded details, for offline reloads of the series block. */
fun TmdbTitleDetails?.toCatalog(): TitleCatalog = TitleCatalog(
    seasons = this?.seasons.orEmpty().map { season ->
        TitleCatalog.Season(
            seasonNumber = season.seasonNumber,
            name = season.name,
            episodeCount = season.episodeCount,
            airYear = season.airYear,
        )
    },
)

/** Catalog seasons in the episodes feature's input shape. */
fun TitleCatalog.toTmdbSeasons(): List<TmdbSeason> = seasons.map { season ->
    TmdbSeason(
        seasonNumber = season.seasonNumber,
        name = season.name,
        episodeCount = season.episodeCount,
        airYear = season.airYear,
        posterPath = null,
    )
}
