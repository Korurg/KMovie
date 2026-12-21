package com.github.korurg.database.domain.tmdb

import com.github.korurg.shared.media.MediaType

/**
 * What to save for a TMDB title.
 *
 * A summary fetched from a popular/search response and a full details response share
 * this request: omitted scalar fields keep what is already stored, while a non-null
 * value updates it. [genreIds] is nullable for the same reason: `null` leaves existing
 * links alone, an empty list clears them.
 */
data class TmdbTitleSaveRequest(
    /** Media type. */
    val mediaType: MediaType,
    /** TMDB identifier. */
    val tmdbId: Long,
    /** Localized text to store for this response language. */
    val translation: TmdbTitleTranslation,
    /** Genre ids to link; `null` leaves existing links unchanged. */
    val genreIds: List<Int>? = null,
    /** Original language code. */
    val originalLanguage: String? = null,
    /** TMDB poster path. */
    val posterPath: String? = null,
    /** TMDB backdrop path. */
    val backdropPath: String? = null,
    /** Movie release date. */
    val releaseDate: String? = null,
    /** Series first air date. */
    val firstAirDate: String? = null,
    /** Series last air date. */
    val lastAirDate: String? = null,
    /** Production status. */
    val status: String? = null,
    /** Movie runtime in minutes. */
    val runtimeMinutes: Int? = null,
    /** Typical series episode runtime in minutes. */
    val episodeRunTimeMinutes: Int? = null,
    /** Number of seasons. */
    val numberOfSeasons: Int? = null,
    /** Number of episodes. */
    val numberOfEpisodes: Int? = null,
    /** Homepage. */
    val homepage: String? = null,
    /** IMDb identifier. */
    val imdbId: String? = null,
    /** TVDB identifier. */
    val tvdbId: Long? = null,
    /** Budget. */
    val budget: Long? = null,
    /** Revenue. */
    val revenue: Long? = null,
    /** Average vote. */
    val voteAverage: Double? = null,
    /** Number of votes. */
    val voteCount: Int? = null,
    /** Popularity score. */
    val popularity: Double? = null,
    /** Adult flag. */
    val adult: Boolean? = null,
    /** When full details were fetched; `null` keeps the existing mark. */
    val detailsFetchedAt: Long? = null,
)
