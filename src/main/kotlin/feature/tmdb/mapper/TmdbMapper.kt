package com.github.korurg.feature.tmdb.mapper

import com.github.korurg.feature.tmdb.api.response.RawCastMember
import com.github.korurg.feature.tmdb.api.response.RawCrewMember
import com.github.korurg.feature.tmdb.api.response.RawTitle
import com.github.korurg.feature.tmdb.api.response.RawTitleDetails
import com.github.korurg.feature.tmdb.domain.TmdbCastMember
import com.github.korurg.feature.tmdb.domain.TmdbGenre
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbTitle
import com.github.korurg.feature.tmdb.domain.TmdbTitleDetails
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType

private const val YEAR_LENGTH = 4

/**
 * Maps TMDB's wire DTOs to the app models.
 *
 * The two shapes differ where the API does: movie and series share one DTO, so
 * `title`/`name` and `release_date`/`first_air_date` are resolved here once; the
 * localized fallbacks are applied here too. The service stays about calls and
 * caching policy.
 */
internal fun RawTitle.toTitle(fallbackType: MediaType? = null): TmdbTitle? {
    val type = MediaType.of(mediaType) ?: fallbackType ?: return null
    val name = displayTitle?.takeIf { it.isNotBlank() } ?: return null
    return TmdbTitle(
        id = TmdbId.of(id),
        type = type,
        title = name,
        originalTitle = originalDisplayTitle?.takeIf { it.isNotBlank() && it != name },
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseYear = releaseDay?.take(YEAR_LENGTH)?.toIntOrNull(),
        voteAverage = voteAverage,
        voteCount = voteCount,
        genreIds = genreIds,
    )
}

internal fun RawTitleDetails.toDetails(type: MediaType): TmdbTitleDetails {
    val name = displayTitle?.takeIf { it.isNotBlank() }.orEmpty()
    val credits = credits
    return TmdbTitleDetails(
        id = TmdbId.of(id),
        type = type,
        title = name,
        originalTitle = originalDisplayTitle?.takeIf { it.isNotBlank() && it != name },
        overview = overview,
        tagline = tagline,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseYear = releaseDay?.take(YEAR_LENGTH)?.toIntOrNull(),
        voteAverage = voteAverage,
        voteCount = voteCount,
        genres = genres.map { TmdbGenre(it.id, it.name) },
        countries = productionCountries.map { it.name }.filter { it.isNotBlank() },
        minutes = minutes?.takeIf { it > 0 },
        seasons = seasons
            .filter { it.seasonNumber > 0 }
            .map {
                TmdbSeason(
                    seasonNumber = it.seasonNumber,
                    name = it.name.ifBlank { "Season ${it.seasonNumber}" },
                    episodeCount = it.episodeCount,
                    airYear = it.airDate?.take(YEAR_LENGTH)?.toIntOrNull(),
                    posterPath = it.posterPath,
                )
            },
        numberOfSeasons = numberOfSeasons,
        numberOfEpisodes = numberOfEpisodes,
        imdbId = externalIds?.imdbId?.takeIf { it.isNotBlank() },
        cast = credits?.cast.orEmpty()
            .sortedBy { it.order }
            .take(MAX_CAST)
            .map { member: RawCastMember ->
                TmdbCastMember(member.name, member.character.takeIf { it.isNotBlank() })
            },
        directors = credits?.crew.orEmpty()
            .filter { crew: RawCrewMember -> crew.job.equals("Director", true) || crew.job.equals("Creator", true) }
            .map { crew: RawCrewMember -> crew.name }
            .distinct(),
        homepage = homepage?.takeIf { it.isNotBlank() },
    )
}

private const val MAX_CAST = 12
