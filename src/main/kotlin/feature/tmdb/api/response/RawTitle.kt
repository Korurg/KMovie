package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of `search/multi`, `movie/popular` or `tv/popular`. */
@Serializable
data class RawTitle(
    /** Identifier. */
    val id: Long = 0,
    /** Present only in `search/multi`; popular lists are per media type. */
    @SerialName("media_type") val mediaType: String? = null,
    /** Whether adult. */
    val adult: Boolean = false,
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
    /** TMDB poster path. */
    @SerialName("poster_path") val posterPath: String? = null,
    /** TMDB backdrop path. */
    @SerialName("backdrop_path") val backdropPath: String? = null,
    /** Release date. */
    @SerialName("release_date") val releaseDate: String? = null,
    /** First air date. */
    @SerialName("first_air_date") val firstAirDate: String? = null,
    /** Average vote. */
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    /** Number of votes. */
    @SerialName("vote_count") val voteCount: Int = 0,
    /** Original language. */
    @SerialName("original_language") val originalLanguage: String? = null,
    /** Popularity. */
    val popularity: Double = 0.0,
    /** Genre ids. */
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
) {
    /** Localized name, whichever field the media type uses. */
    val displayTitle: String? get() = title?.takeIf { it.isNotBlank() } ?: name

    /** Original display title. */
    val originalDisplayTitle: String? get() = originalTitle ?: originalName

    /** Release day. */
    val releaseDay: String? get() = releaseDate?.takeIf { it.isNotBlank() } ?: firstAirDate
}
