package com.github.korurg.feature.title.domain

/** Outcome of watching a release from the title card. */
sealed interface TitleWatchOutcome {
    /** Playback was started. */
    data object Watching : TitleWatchOutcome

    /** The scenario failed; the screen maps the typed reason to its message. */
    data class Failed(
        /** Failure reason. */
        val reason: TitleWatchFailure,
    ) : TitleWatchOutcome
}
