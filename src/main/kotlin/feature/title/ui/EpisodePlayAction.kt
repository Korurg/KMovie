package com.github.korurg.feature.title.ui

import com.github.korurg.shared.release.SearchResult

/** What pressing the play control of one episode row does. */
sealed interface EpisodePlayAction {
    /** The episode already has a downloaded file to play. */
    data object File : EpisodePlayAction

    /** The episode has no file yet, but a suitable release can start it. */
    data class Release(
        /** Release that holds the episode and was picked by the card's ranking. */
        val release: SearchResult,
    ) : EpisodePlayAction

    /** The row cannot start right now, and [reason] says why. */
    data class Unavailable(
        /** Why the play control is disabled. */
        val reason: EpisodePlayBlock,
    ) : EpisodePlayAction
}
