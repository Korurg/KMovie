package com.github.korurg.feature.episodes.domain

/**
 * How a card opens: from a TMDB suggestion or from a Jackett result.
 *
 * The distinction exists only at the entry point. Everything after it works on the
 * neutral card model, so a title with no TMDB metadata is not a special screen.
 */
sealed interface TitleTarget {
    /** A TMDB suggestion or popular item: details arrive from the catalog. */
    data class Tmdb(
        val id: com.github.korurg.shared.id.TmdbId,
        val type: com.github.korurg.shared.media.MediaType,
        val title: String,
        val originalTitle: String?,
        val releaseYear: Int?,
    ) : TitleTarget

    /** A Jackett release: the name and year come from the release title. */
    data class Release(
        val name: String,
        val originalName: String?,
        val year: Int?,
        val type: com.github.korurg.shared.media.MediaType,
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
        val name: String,
        val year: Int?,
        val type: com.github.korurg.shared.media.MediaType,
        /** Episode the card should highlight, when the file name resolved one. */
        val season: Int?,
        val episode: Int?,
    ) : TitleTarget
}

/** Name of the entry point, whatever kind it is: the floor of a card. */
fun TitleTarget.nameOf(): String = when (this) {
    is TitleTarget.Tmdb -> title
    is TitleTarget.Release -> name
    is TitleTarget.Resume -> name
}

/** Year of the entry point itself, without any metadata lookup. */
fun TitleTarget.yearOf(): Int? = when (this) {
    is TitleTarget.Tmdb -> releaseYear
    is TitleTarget.Release -> year
    is TitleTarget.Resume -> year
}

/** Media type the entry point declares. */
fun TitleTarget.typeOf(): com.github.korurg.shared.media.MediaType = when (this) {
    is TitleTarget.Tmdb -> type
    is TitleTarget.Release -> type
    is TitleTarget.Resume -> type
}
