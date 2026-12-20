package com.github.korurg.feature.search.domain

import com.github.korurg.shared.media.MediaType

/** What the shell should open when the user picks a search result. */
sealed interface SearchOpenTarget {
    /** A title known to TMDB. */
    data class Tmdb(
        /** TMDB identifier. */
        val id: Int,
        /** Media type. */
        val type: MediaType,
        /** Localized or release name. */
        val title: String,
        /** Original title, when known. */
        val originalTitle: String? = null,
        /** Release year. */
        val releaseYear: Int? = null,
    ) : SearchOpenTarget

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
    ) : SearchOpenTarget
}
