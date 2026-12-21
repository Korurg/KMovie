package com.github.korurg.feature.tmdb.mapper

import com.github.korurg.feature.tmdb.api.response.RawCastMember
import com.github.korurg.feature.tmdb.api.response.RawCrewMember
import com.github.korurg.feature.tmdb.api.response.RawTitle
import com.github.korurg.feature.tmdb.api.response.RawTitleDetails
import com.github.korurg.feature.tmdb.domain.TmdbCastMember
import com.github.korurg.feature.tmdb.domain.TmdbCompany
import com.github.korurg.feature.tmdb.domain.TmdbCountry
import com.github.korurg.feature.tmdb.domain.TmdbCrewMember
import com.github.korurg.feature.tmdb.domain.TmdbGenre
import com.github.korurg.feature.tmdb.domain.TmdbSeason
import com.github.korurg.feature.tmdb.domain.TmdbSpokenLanguage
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
        seasons = seasons(),
        numberOfSeasons = numberOfSeasons,
        numberOfEpisodes = numberOfEpisodes,
        imdbId = externalIds?.imdbId?.takeIf { it.isNotBlank() },
        cast = cast(),
        directors = directors(),
        homepage = homepage?.takeIf { it.isNotBlank() },
        productionCountries = productionCountries.map { TmdbCountry(it.iso, it.name) },
        companies = productionCompanies.map {
            TmdbCompany(it.id, it.name, it.logoPath, it.originCountry)
        },
        spokenLanguages = spokenLanguages.map { TmdbSpokenLanguage(it.iso, it.name) },
        crew = crew(),
        releaseDate = releaseDate?.takeIf { it.isNotBlank() },
        firstAirDate = firstAirDate?.takeIf { it.isNotBlank() },
        lastAirDate = lastAirDate?.takeIf { it.isNotBlank() },
        originalLanguage = originalLanguage?.takeIf { it.isNotBlank() },
        status = status?.takeIf { it.isNotBlank() },
        runtimeMinutes = runtime?.takeIf { it > 0 },
        episodeRunTimeMinutes = episodeRunTime.firstOrNull()?.takeIf { it > 0 },
        tvdbId = externalIds?.tvdbId,
        budget = budget,
        revenue = revenue,
    )
}

private fun RawTitleDetails.seasons(): List<TmdbSeason> = seasons
    .filter { it.seasonNumber > 0 }
    .map {
        TmdbSeason(
            seasonNumber = it.seasonNumber,
            name = it.name.ifBlank { "Season ${it.seasonNumber}" },
            episodeCount = it.episodeCount,
            airYear = it.airDate?.take(YEAR_LENGTH)?.toIntOrNull(),
            posterPath = it.posterPath,
            tmdbSeasonId = it.id.takeIf { seasonId -> seasonId > 0 },
            airDate = it.airDate?.takeIf { date -> date.isNotBlank() },
            overview = it.overview.takeIf { text -> text.isNotBlank() },
        )
    }

private fun RawTitleDetails.cast(): List<TmdbCastMember> = credits?.cast.orEmpty()
    .sortedBy { it.order }
    .take(MAX_CAST)
    .map { member: RawCastMember ->
        TmdbCastMember(
            name = member.name,
            character = member.character.takeIf { it.isNotBlank() },
            id = member.id.takeIf { it > 0 },
            profilePath = member.profilePath,
        )
    }

private fun RawTitleDetails.crew(): List<TmdbCrewMember> = credits?.crew.orEmpty().map { member ->
    TmdbCrewMember(member.id, member.name, member.job, member.department)
}

private fun RawTitleDetails.directors(): List<String> = credits?.crew.orEmpty()
    .filter { crew: RawCrewMember -> crew.job.equals("Director", true) || crew.job.equals("Creator", true) }
    .map { crew: RawCrewMember -> crew.name }
    .distinct()

private const val MAX_CAST = 12
