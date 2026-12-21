package com.github.korurg.feature.tmdb.domain

import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType

/** Full detail for the item view: `append_to_response=credits,external_ids`. */
data class TmdbTitleDetails(
    /** Identifier. */
    val id: TmdbId,
    /** Type. */
    val type: MediaType,
    /** Title. */
    val title: String,
    /** Original title. */
    val originalTitle: String?,
    /** Overview text. */
    val overview: String,
    /** Tagline. */
    val tagline: String,
    /** TMDB poster path. */
    val posterPath: String?,
    /** TMDB backdrop path. */
    val backdropPath: String?,
    /** Release year. */
    val releaseYear: Int?,
    /** Average vote. */
    val voteAverage: Double,
    /** Number of votes. */
    val voteCount: Int,
    /** Genres. */
    val genres: List<TmdbGenre>,
    /** Countries. */
    val countries: List<String>,
    /** Minutes. */
    val minutes: Int?,
    /** Seasons. */
    val seasons: List<TmdbSeason>,
    /** Number of seasons. */
    val numberOfSeasons: Int?,
    /** Number of episodes. */
    val numberOfEpisodes: Int?,
    /** Imdb ID. */
    val imdbId: String?,
    /** Cast. */
    val cast: List<TmdbCastMember>,
    /** Directors. */
    val directors: List<String>,
    /** Homepage. */
    val homepage: String?,
    /** Production countries with ISO codes. */
    val productionCountries: List<TmdbCountry> = emptyList(),
    /** Production companies. */
    val companies: List<TmdbCompany> = emptyList(),
    /** Spoken languages. */
    val spokenLanguages: List<TmdbSpokenLanguage> = emptyList(),
    /** Full crew records. */
    val crew: List<TmdbCrewMember> = emptyList(),
    /** Movie release date. */
    val releaseDate: String? = null,
    /** Series first air date. */
    val firstAirDate: String? = null,
    /** Series last air date. */
    val lastAirDate: String? = null,
    /** Original language code. */
    val originalLanguage: String? = null,
    /** Production status. */
    val status: String? = null,
    /** Movie runtime in minutes. */
    val runtimeMinutes: Int? = null,
    /** Typical series episode runtime in minutes. */
    val episodeRunTimeMinutes: Int? = null,
    /** TVDB identifier. */
    val tvdbId: Long? = null,
    /** Budget. */
    val budget: Long? = null,
    /** Revenue. */
    val revenue: Long? = null,
) {
    /** Stable key. */
    val key: String get() = "${type.apiValue}:${id.value}"
}
