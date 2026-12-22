package com.github.korurg.feature.search.domain

/** Outcome of the watch pipeline as seen by the search screen. */
sealed interface SearchWatchOutcome {
    /** Playback was started for the chosen file. */
    data object Watching : SearchWatchOutcome

    /** The scenario failed; the screen maps the typed reason to its message. */
    data class Failed(
        /** Failure reason. */
        val reason: SearchWatchFailure,
    ) : SearchWatchOutcome
}
