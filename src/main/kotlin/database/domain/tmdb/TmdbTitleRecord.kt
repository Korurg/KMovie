package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.media.MediaType

/** A TMDB title row as the rest of the database layer sees it. */
data class TmdbTitleRecord(
    /** Identifier. */
    val id: Long,
    /** TMDB identifier. */
    val tmdbId: Long,
    /** Media type. */
    val mediaType: MediaType,
    /** Original language code. */
    val originalLanguage: String?,
    /** TMDB poster path. */
    val posterPath: String?,
    /** TMDB backdrop path. */
    val backdropPath: String?,
    /** Movie release date. */
    val releaseDate: String?,
    /** Series first air date. */
    val firstAirDate: String?,
    /** Series last air date. */
    val lastAirDate: String?,
    /** Production status. */
    val status: String?,
    /** Movie runtime in minutes. */
    val runtimeMinutes: Int?,
    /** Typical series episode runtime in minutes. */
    val episodeRunTimeMinutes: Int?,
    /** Number of seasons. */
    val numberOfSeasons: Int?,
    /** Number of episodes. */
    val numberOfEpisodes: Int?,
    /** Homepage. */
    val homepage: String?,
    /** IMDb identifier. */
    val imdbId: String?,
    /** TVDB identifier. */
    val tvdbId: Long?,
    /** Budget. */
    val budget: Long?,
    /** Revenue. */
    val revenue: Long?,
    /** Average vote. */
    val voteAverage: Double?,
    /** Number of votes. */
    val voteCount: Int?,
    /** Popularity score. */
    val popularity: Double?,
    /** Adult flag. */
    val adult: Boolean?,
    /** When full details were last fetched, or `null` for a summary-only row. */
    val detailsFetchedAt: Long?,
    /** Updated at. */
    val updatedAt: Long,
)
