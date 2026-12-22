package com.github.korurg.feature.library.domain

/** Outcome of the "watch this release" pipeline. */
sealed interface WatchOutcome {
    /** Playback was started for the chosen file. */
    data object Watching : WatchOutcome

    /** The scenario failed; the screen maps the typed reason to its message. */
    data class Failed(
        /** Failure reason. */
        val reason: LibraryFailure,
    ) : WatchOutcome
}
