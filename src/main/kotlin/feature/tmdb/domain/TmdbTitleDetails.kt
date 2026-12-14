package com.github.korurg.feature.tmdb.domain

import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType

/** Full detail for the item view: `append_to_response=credits,external_ids`. */
data class TmdbTitleDetails(
    val id: TmdbId,
    val type: MediaType,
    val title: String,
    val originalTitle: String?,
    val overview: String,
    val tagline: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseYear: Int?,
    val voteAverage: Double,
    val voteCount: Int,
    val genres: List<TmdbGenre>,
    val countries: List<String>,
    val minutes: Int?,
    val seasons: List<TmdbSeason>,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val imdbId: String?,
    val cast: List<TmdbCastMember>,
    val directors: List<String>,
    val homepage: String?,
) {
    val key: String get() = "${type.apiValue}:${id.value}"
}
