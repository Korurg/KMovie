package com.github.korurg.feature.search.domain

/** Outcome of the watch pipeline as seen by the search screen. */
sealed interface SearchWatchOutcome {
    /** Playback was started for the chosen file. */
    data object Watching : SearchWatchOutcome

    /** The scenario failed; [messageKey] is an i18n key localized by the screen. */
    data class Failed(
        /** Message key. */
        val messageKey: String,
    ) : SearchWatchOutcome
}
