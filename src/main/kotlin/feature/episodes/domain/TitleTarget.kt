package com.github.korurg.feature.episodes.domain
import com.github.korurg.shared.id.TmdbId
import com.github.korurg.shared.media.MediaType

/**
 * How a card opens: from a TMDB suggestion or from a Jackett result.
 *
 * The distinction exists only at the entry point. Everything after it works on the
 * neutral card model, so a title with no TMDB metadata is not a special screen.
 */
sealed interface TitleTarget {
    /** Name of the entry point: the floor of a card. */
    val name: String

    /** Year the entry point itself knows, without any metadata lookup. */
    val year: Int?

    /** Media type the entry point declares. */
    val type: MediaType

    /** A TMDB suggestion or popular item: details arrive from the catalog. */
    data class Tmdb(
        /** Identifier. */
        val id: TmdbId,
        override val type: MediaType,
        /** Title. */
        val title: String,
        /** Original title. */
        val originalTitle: String?,
        /** Release year. */
        val releaseYear: Int?,
    ) : TitleTarget {
        override val name: String get() = title
        override val year: Int? get() = releaseYear
    }

    /** A Jackett release: the name and year come from the release title. */
    data class Release(
        override val name: String,
        /** Original name. */
        val originalName: String?,
        override val year: Int?,
        override val type: MediaType,
    ) : TitleTarget

    /**
     * A resume note from the home rail: a torrent file and where the user stopped.
     *
     * It is a card entry point like the other two, and deliberately not a separate
     * "play" action: the rail is the only "continue watching" the app has, and opening
     * the card is what lets the user pick another episode or release. The file itself
     * is described by [torrentHash], [filePath] and [fileName]; the title is resolved
     * from the torrent's release link, or from [name] when there is none.
     */
    data class Resume(
        val torrentHash: String,
        val filePath: String,
        val fileName: String,
        /** Name of the release or torrent, the floor when no title is linked. */
        override val name: String,
        override val year: Int?,
        override val type: MediaType,
        /** Episode the card should highlight, when the file name resolved one. */
        val season: Int?,
        /** Episode. */
        val episode: Int?,
    ) : TitleTarget
}
