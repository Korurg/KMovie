package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Full detail of one title: `/movie/{id}` or `/tv/{id}` with `append_to_response`. */
@Serializable
data class RawTitleDetails(
    /** Identifier. */
    val id: Long = 0,
    /** Title. */
    val title: String? = null,
    /** Original title. */
    @SerialName("original_title") val originalTitle: String? = null,
    /** Name. */
    val name: String? = null,
    /** Original name. */
    @SerialName("original_name") val originalName: String? = null,
    /** Overview text. */
    val overview: String = "",
    /** Tagline. */
    val tagline: String = "",
    /** Status. */
    val status: String? = null,
    /** TMDB poster path. */
    @SerialName("poster_path") val posterPath: String? = null,
    /** TMDB backdrop path. */
    @SerialName("backdrop_path") val backdropPath: String? = null,
    /** Release date. */
    @SerialName("release_date") val releaseDate: String? = null,
    /** First air date. */
    @SerialName("first_air_date") val firstAirDate: String? = null,
    /** Last air date. */
    @SerialName("last_air_date") val lastAirDate: String? = null,
    /** Average vote. */
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    /** Number of votes. */
    @SerialName("vote_count") val voteCount: Int = 0,
    /** Original language. */
    @SerialName("original_language") val originalLanguage: String? = null,
    /** Spoken languages. */
    @SerialName("spoken_languages") val spokenLanguages: List<RawSpokenLanguage> = emptyList(),
    /** Runtime. */
    val runtime: Int? = null,
    /** Episode run time. */
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    /** Number of seasons. */
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    /** Number of episodes. */
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    /** Genres. */
    val genres: List<RawGenre> = emptyList(),
    /** Production countries. */
    @SerialName("production_countries") val productionCountries: List<RawCountry> = emptyList(),
    /** Production companies. */
    @SerialName("production_companies") val productionCompanies: List<RawCompany> = emptyList(),
    /** Homepage. */
    val homepage: String? = null,
    /** IMDb ID. */
    @SerialName("imdb_id") val imdbId: String? = null,
    /** Budget. */
    val budget: Long? = null,
    /** Revenue. */
    val revenue: Long? = null,
    /** Credits. */
    val credits: RawCredits? = null,
    /** External ids. */
    @SerialName("external_ids") val externalIds: RawExternalIds? = null,
    /** Seasons. */
    val seasons: List<RawSeason> = emptyList(),
) {
    /** Display title. */
    val displayTitle: String? get() = title?.takeIf { it.isNotBlank() } ?: name

    /** Original display title. */
    val originalDisplayTitle: String? get() = originalTitle ?: originalName

    /** Release day. */
    val releaseDay: String? get() = releaseDate?.takeIf { it.isNotBlank() } ?: firstAirDate

    /** Full detail for the item view: `append_to_response=credits,external_ids`. */
    val minutes: Int? get() = runtime ?: episodeRunTime.firstOrNull()
}
