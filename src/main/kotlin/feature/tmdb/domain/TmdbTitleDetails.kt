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
) {
    /** Stable key. */
    val key: String get() = "${type.apiValue}:${id.value}"
}
