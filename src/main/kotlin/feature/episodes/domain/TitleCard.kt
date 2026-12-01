package com.github.korurg.feature.episodes.domain

import com.github.korurg.shared.language.Language
import com.github.korurg.shared.media.MediaType

/**
 * Everything the title card shows, assembled from whatever sources answered.
 *
 * The model is deliberately flat and complete: a composable reads a field and never
 * asks "do we have TMDB?". The builder resolves that question once, so the states
 * "metadata only", "releases only" and "both" render as the same screen with more or
 * fewer blocks filled.
 */
data class TitleCard(
    val mediaType: MediaType,
    /** Localized name: TMDB's, or the one parsed out of a release. */
    val title: String,
    val originalTitle: String?,
    val releaseYear: Int?,
    val posterPath: String?,
    val backdropPath: String?,
    val voteAverage: Double?,
    val tagline: String?,
    val overview: String?,
    val genres: List<String>,
    val countries: List<String>,
    /** Minutes of a film; `null` for a series and when nothing is known. */
    val runtimeMinutes: Int?,
    val numberOfSeasons: Int?,
    val numberOfEpisodes: Int?,
    val cast: List<CardPerson>,
    val directors: List<String>,
    val imdbId: String?,
    val homepage: String?,
    /** True when at least one source produced the card at all. */
    val hasMetadata: Boolean,
    /**
     * A torrent file the card was opened from, when it was opened from a resume note.
     *
     * It marks the episode the user stopped at and is what the hero's primary button
     * continues; for a card opened any other way it stays null and the button resumes
     * whatever the series block considers next.
     */
    val resumeFile: ResumeFile? = null,
) {
    /** The file of a resume note, as the card remembers it. */
    data class ResumeFile(
        val torrentHash: String,
        val filePath: String,
        val fileName: String,
        val season: Int? = null,
        val episode: Int? = null,
    )

    val isSeries: Boolean get() = mediaType == MediaType.TV
}

/** One name of the cast block: TMDB's credit, or nothing when there is no catalog. */
data class CardPerson(
    val name: String,
    val role: String?,
    val photoPath: String?,
)

/** Facts block of the card: only the rows that have a value are kept. */
fun TitleCard.facts(language: Language): List<CardFact> = buildList {
    releaseYear?.let { add(CardFact("year", it.toString())) }
    if (isSeries) {
        numberOfSeasons?.takeIf { it > 0 }?.let { add(CardFact("seasons", it.toString())) }
        numberOfEpisodes?.takeIf { it > 0 }?.let { add(CardFact("episodes", it.toString())) }
    } else {
        runtimeMinutes?.let { add(CardFact("duration", "$it") ) }
    }
    countries.firstOrNull()?.let { add(CardFact("country", it)) }
    imdbId?.let { add(CardFact("imdb", it)) }
}

/** A labelled fact of the block. [labelKey] is an i18n key, not text. */
data class CardFact(val labelKey: String, val value: String)
