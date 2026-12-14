package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Full detail of one title: `/movie/{id}` or `/tv/{id}` with `append_to_response`. */
@Serializable
data class RawTitleDetails(
    val id: Long = 0,
    val title: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    val name: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    val overview: String = "",
    val tagline: String = "",
    val status: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("last_air_date") val lastAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("spoken_languages") val spokenLanguages: List<RawSpokenLanguage> = emptyList(),
    val runtime: Int? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int> = emptyList(),
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    val genres: List<RawGenre> = emptyList(),
    @SerialName("production_countries") val productionCountries: List<RawCountry> = emptyList(),
    @SerialName("production_companies") val productionCompanies: List<RawCompany> = emptyList(),
    val homepage: String? = null,
    @SerialName("imdb_id") val imdbId: String? = null,
    val budget: Long? = null,
    val revenue: Long? = null,
    val credits: RawCredits? = null,
    @SerialName("external_ids") val externalIds: RawExternalIds? = null,
    val seasons: List<RawSeason> = emptyList(),
) {
    val displayTitle: String? get() = title?.takeIf { it.isNotBlank() } ?: name

    val originalDisplayTitle: String? get() = originalTitle ?: originalName

    val releaseDay: String? get() = releaseDate?.takeIf { it.isNotBlank() } ?: firstAirDate

    /** Full detail for the item view: `append_to_response=credits,external_ids`. */
    val minutes: Int? get() = runtime ?: episodeRunTime.firstOrNull()
}
