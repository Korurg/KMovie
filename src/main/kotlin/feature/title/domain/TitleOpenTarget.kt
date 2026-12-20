package com.github.korurg.feature.title.domain

import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType

/** What the title card was opened from. */
sealed interface TitleOpenTarget {
    /** A title known to TMDB. */
    data class Tmdb(
        /** TMDB identifier. */
        val id: TmdbId,
        /** Media type. */
        val type: MediaType,
        /** Localized or release name. */
        val title: String,
        /** Original title, when known. */
        val originalTitle: String? = null,
        /** Release year. */
        val releaseYear: Int? = null,
    ) : TitleOpenTarget

    /** A title known only by its release name. */
    data class Release(
        /** Name. */
        val name: String,
        /** Original name. */
        val originalName: String?,
        /** Release year. */
        val year: Int?,
        /** Media type. */
        val type: MediaType,
    ) : TitleOpenTarget

    /** A title opened from a watched file. */
    data class Resume(
        /** Torrent hash. */
        val torrentHash: String,
        /** File path in the torrent. */
        val filePath: String,
        /** File name. */
        val fileName: String,
        /** Name. */
        val name: String,
        /** Release year. */
        val year: Int?,
        /** Media type. */
        val type: MediaType,
        /** Season number, when known. */
        val season: Int? = null,
        /** Episode number, when known. */
        val episode: Int? = null,
    ) : TitleOpenTarget
}
