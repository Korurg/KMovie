package com.github.korurg.feature.tmdb.mapper

import com.github.korurg.database.domain.tmdb.GenreRow
import com.github.korurg.database.domain.tmdb.TmdbCastRecord
import com.github.korurg.database.domain.tmdb.TmdbCompanyRecord
import com.github.korurg.database.domain.tmdb.TmdbCountryRecord
import com.github.korurg.database.domain.tmdb.TmdbCrewRecord
import com.github.korurg.database.domain.tmdb.TmdbPopularRecord
import com.github.korurg.database.domain.tmdb.TmdbSeasonRecord
import com.github.korurg.database.domain.tmdb.TmdbSeasonSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbSpokenLanguageRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleGenreRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleRecord
import com.github.korurg.database.domain.tmdb.TmdbTitleRelations
import com.github.korurg.database.domain.tmdb.TmdbTitleSaveRequest
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslation
import com.github.korurg.database.domain.tmdb.TmdbTitleTranslationRecord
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
import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

private const val YEAR_LENGTH = 4
private const val DIRECTOR_JOB = "Director"
private const val CREATOR_JOB = "Creator"
private const val DIRECTOR_DEPARTMENT = "Directing"

/** Maps feature details into the save requests of the normalized TMDB tables. */
internal fun TmdbTitleDetails.toTitleSaveRequest(
    language: Language,
    detailsFetchedAt: Long? = null,
): TmdbTitleSaveRequest = TmdbTitleSaveRequest(
    mediaType = type,
    tmdbId = id.value,
    translation = TmdbTitleTranslation(
        language = language,
        title = title,
        originalTitle = originalTitle,
        overview = overview.takeIf { it.isNotBlank() },
        tagline = tagline.takeIf { it.isNotBlank() },
    ),
    genreIds = genres.map { it.id },
    originalLanguage = originalLanguage,
    posterPath = posterPath,
    backdropPath = backdropPath,
    releaseDate = releaseDate ?: releaseYear?.toString()?.takeIf { type == MediaType.MOVIE },
    firstAirDate = firstAirDate ?: releaseYear?.toString()?.takeIf { type == MediaType.TV },
    lastAirDate = lastAirDate,
    status = status,
    runtimeMinutes = runtimeMinutes ?: minutes.takeIf { type == MediaType.MOVIE },
    episodeRunTimeMinutes = episodeRunTimeMinutes ?: minutes.takeIf { type == MediaType.TV },
    numberOfSeasons = numberOfSeasons,
    numberOfEpisodes = numberOfEpisodes,
    homepage = homepage,
    imdbId = imdbId,
    tvdbId = tvdbId,
    budget = budget,
    revenue = revenue,
    voteAverage = voteAverage,
    voteCount = voteCount,
    detailsFetchedAt = detailsFetchedAt,
)

/** Maps a popular summary into the same normalized title save request; year-only dates keep summaries. */
internal fun TmdbTitle.toTitleSaveRequest(language: Language): TmdbTitleSaveRequest {
    val year = releaseYear?.toString()
    return TmdbTitleSaveRequest(
        mediaType = type,
        tmdbId = id.value,
        translation = TmdbTitleTranslation(
            language = language,
            title = title,
            originalTitle = originalTitle,
            overview = overview.takeIf { it.isNotBlank() },
        ),
        genreIds = genreIds,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = year?.takeIf { type == MediaType.MOVIE },
        firstAirDate = year?.takeIf { type == MediaType.TV },
        voteAverage = voteAverage,
        voteCount = voteCount,
    )
}

internal fun TmdbPopularRecord.toTmdbTitle(): TmdbTitle {
    val date = title.releaseDate ?: title.firstAirDate
    return TmdbTitle(
        id = TmdbId.of(title.tmdbId),
        type = title.mediaType,
        title = translation?.title.orEmpty(),
        originalTitle = translation?.originalTitle,
        overview = translation?.overview.orEmpty(),
        posterPath = title.posterPath,
        backdropPath = title.backdropPath,
        releaseYear = date?.take(YEAR_LENGTH)?.toIntOrNull(),
        voteAverage = title.voteAverage ?: 0.0,
        voteCount = title.voteCount ?: 0,
        genreIds = genreIds,
    )
}

internal fun TmdbTitleDetails.toRelations(): TmdbTitleRelations = TmdbTitleRelations(
    cast = cast.map { member ->
        TmdbCastRecord(
            personId = member.id ?: fallbackPersonId(member.name),
            name = member.name,
            profilePath = member.profilePath,
            character = member.character,
        )
    },
    crew = crewRecords(),
    countries = if (productionCountries.isNotEmpty()) {
        productionCountries.map { TmdbCountryRecord(it.isoCode, it.name) }
    } else {
        countries.map { TmdbCountryRecord(isoCode = it, name = it) }
    },
    companies = companies.map { TmdbCompanyRecord(it.companyId, it.name, it.logoPath, it.originCountry) },
    spokenLanguages = spokenLanguages.map { TmdbSpokenLanguageRecord(it.isoCode, it.name) },
)

internal fun TmdbTitleDetails.toSeasonSaveRequests(language: Language): List<TmdbSeasonSaveRequest> =
    seasons.map { season ->
        TmdbSeasonSaveRequest(
            seasonNumber = season.seasonNumber,
            tmdbSeasonId = season.tmdbSeasonId,
            episodeCount = season.episodeCount,
            airDate = season.airDate ?: season.airYear?.toString(),
            posterPath = season.posterPath,
            language = language,
            name = season.name,
            overview = season.overview,
        )
    }

internal fun TmdbTitleDetails.genreRows(): List<GenreRow> = genres.map { GenreRow(it.id, it.name, type) }

internal fun TmdbSeasonRecord.toTmdbSeason(): TmdbSeason = TmdbSeason(
    seasonNumber = seasonNumber,
    name = name ?: "Season $seasonNumber",
    episodeCount = episodeCount,
    airYear = airDate?.take(YEAR_LENGTH)?.toIntOrNull(),
    posterPath = posterPath,
    tmdbSeasonId = tmdbSeasonId,
    airDate = airDate,
    overview = overview,
)

/** Maps the normalized rows back into the feature details model. */
internal fun TmdbTitleRecord.toDetails(
    translation: TmdbTitleTranslationRecord?,
    genres: List<TmdbTitleGenreRecord>,
    relations: TmdbTitleRelations,
    seasons: List<TmdbSeasonRecord>,
): TmdbTitleDetails {
    val date = releaseDate ?: firstAirDate
    val crew = relations.crew.map { TmdbCrewMember(it.personId, it.name, it.job, it.department) }
    return TmdbTitleDetails(
        id = TmdbId.of(tmdbId),
        type = mediaType,
        title = translation?.title.orEmpty(),
        originalTitle = translation?.originalTitle,
        overview = translation?.overview.orEmpty(),
        tagline = translation?.tagline.orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseYear = date?.take(YEAR_LENGTH)?.toIntOrNull(),
        voteAverage = voteAverage ?: 0.0,
        voteCount = voteCount ?: 0,
        genres = genres.map { TmdbGenre(it.genreId, it.name ?: it.genreId.toString()) },
        countries = relations.countries.map { it.name },
        minutes = runtimeMinutes ?: episodeRunTimeMinutes,
        seasons = seasons.map { season -> season.toTmdbSeason() },
        numberOfSeasons = numberOfSeasons,
        numberOfEpisodes = numberOfEpisodes,
        imdbId = imdbId,
        cast = relations.cast.map { member ->
            TmdbCastMember(member.name, member.character, id = member.personId, profilePath = member.profilePath)
        },
        directors = crew
            .filter { it.job.equals(DIRECTOR_JOB, true) || it.job.equals(CREATOR_JOB, true) }
            .map { it.name }
            .distinct(),
        homepage = homepage,
        productionCountries = relations.countries.map { TmdbCountry(it.isoCode, it.name) },
        companies = relations.companies.map { TmdbCompany(it.companyId, it.name, it.logoPath, it.originCountry) },
        spokenLanguages = relations.spokenLanguages.map { TmdbSpokenLanguage(it.isoCode, it.name) },
        crew = crew,
        releaseDate = releaseDate,
        firstAirDate = firstAirDate,
        lastAirDate = lastAirDate,
        originalLanguage = originalLanguage,
        status = status,
        runtimeMinutes = runtimeMinutes,
        episodeRunTimeMinutes = episodeRunTimeMinutes,
        tvdbId = tvdbId,
        budget = budget,
        revenue = revenue,
    )
}

private fun TmdbTitleDetails.crewRecords(): List<TmdbCrewRecord> = if (crew.isNotEmpty()) {
    crew.map { TmdbCrewRecord(it.personId, it.name, it.job, it.department) }
} else {
    directors.map { name -> TmdbCrewRecord(fallbackPersonId(name), name, DIRECTOR_JOB, DIRECTOR_DEPARTMENT) }
}

private fun fallbackPersonId(name: String): Long {
    val hash = name.hashCode().toLong()
    return -(if (hash < 0) -hash else hash) - 1L
}
