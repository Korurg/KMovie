package com.github.korurg.feature.tmdb.api.response

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of `search/multi`, `movie/popular` or `tv/popular`. */
@Serializable
data class RawTitle(
    val id: Long = 0,
    /** Present only in `search/multi`; popular lists are per media type. */
    @SerialName("media_type") val mediaType: String? = null,
    val adult: Boolean = false,
    val title: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    val name: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    val overview: String = "",
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
    @SerialName("original_language") val originalLanguage: String? = null,
    val popularity: Double = 0.0,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
) {
    /** Localized name, whichever field the media type uses. */
    val displayTitle: String? get() = title?.takeIf { it.isNotBlank() } ?: name

    val originalDisplayTitle: String? get() = originalTitle ?: originalName

    val releaseDay: String? get() = releaseDate?.takeIf { it.isNotBlank() } ?: firstAirDate
}
