package com.github.korurg.feature.title.domain

import com.github.korurg.shared.status.TitleStatus

/** Everything loaded for one open title card. */
data class TitleLoadResult(
    /** Stored row of the title, `null` when the database failed. */
    val storedTitleId: Long?,
    /** The card as the UI reads it. */
    val card: TitleCardModel?,
    /** Series block; empty for a film. */
    val episodes: TitleEpisodesModel,
    /** Torrents the library holds for the title, newest first. */
    val torrents: List<TitleTorrent>,
    /** Details error, when TMDB answered with a failure. */
    val detailsError: TitleLoadError?,
    /** Key of the resolved TMDB title, `null` when the target has no TMDB match. */
    val catalogKey: String?,
    /** Catalog seasons for later reloads. */
    val catalog: TitleCatalog,
    /** File id of the resume note, once TorrServer answered; `0` when unknown. */
    val resumeFileIndex: Int,
    /** Collection status of the title; `null` when none is set. */
    val status: TitleStatus? = null,
    /** Whether the title is marked as favourite. */
    val favorite: Boolean = false,
)
