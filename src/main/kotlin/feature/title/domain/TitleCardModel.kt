package com.github.korurg.feature.title.domain

import com.github.korurg.shared.media.MediaType

/**
 * Everything the title card shows, assembled from whatever sources answered.
 *
 * The model is deliberately flat and complete: a composable reads a field and never
 * asks "do we have TMDB?". The card builder resolves that question once, so the states
 * "metadata only", "releases only" and "both" render as the same screen with more or
 * fewer blocks filled.
 */
data class TitleCardModel(
    /** Media type. */
    val mediaType: MediaType,
    /** Localized name. */
    val title: String,
    /** Original title. */
    val originalTitle: String? = null,
    /** Release year. */
    val releaseYear: Int? = null,
    /** TMDB poster path. */
    val posterPath: String? = null,
    /** TMDB backdrop path. */
    val backdropPath: String? = null,
    /** Average vote. */
    val voteAverage: Double? = null,
    /** Tagline. */
    val tagline: String? = null,
    /** Overview text. */
    val overview: String? = null,
    /** Genres. */
    val genres: List<String> = emptyList(),
    /** Countries. */
    val countries: List<String> = emptyList(),
    /** Minutes of a film. */
    val runtimeMinutes: Int? = null,
    /** Number of seasons. */
    val numberOfSeasons: Int? = null,
    /** Number of episodes. */
    val numberOfEpisodes: Int? = null,
    /** Cast. */
    val cast: List<TitlePerson> = emptyList(),
    /** Directors. */
    val directors: List<String> = emptyList(),
    /** IMDb ID. */
    val imdbId: String? = null,
    /** Homepage. */
    val homepage: String? = null,
    /** True when the catalog answered and filled the card's metadata. */
    val hasMetadata: Boolean = false,
    /** A torrent file the card was opened from, when it was opened from a resume note. */
    val resumeFile: ResumeFile? = null,
) {
    /** The file of a resume note, as the card remembers it. */
    data class ResumeFile(
        /** Torrent hash. */
        val torrentHash: String,
        /** File path. */
        val filePath: String,
        /** File name. */
        val fileName: String,
        /** Season. */
        val season: Int? = null,
        /** Episode. */
        val episode: Int? = null,
    )

    /** Whether series. */
    val isSeries: Boolean get() = mediaType == MediaType.TV
}

/** Facts block of the card: only the rows that have a value are kept. */
fun TitleCardModel.facts(): List<TitleFact> = buildList {
    releaseYear?.let { add(TitleFact("year", it.toString())) }
    if (isSeries) {
        numberOfSeasons?.takeIf { it > 0 }?.let { add(TitleFact("seasons", it.toString())) }
        numberOfEpisodes?.takeIf { it > 0 }?.let { add(TitleFact("episodes", it.toString())) }
    } else {
        runtimeMinutes?.let { add(TitleFact("duration", "$it")) }
    }
    countries.firstOrNull()?.let { add(TitleFact("country", it)) }
    imdbId?.let { add(TitleFact("imdb", it)) }
}
