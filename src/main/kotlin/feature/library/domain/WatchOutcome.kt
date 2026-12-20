package com.github.korurg.feature.library.domain

/** Outcome of the "watch this release" pipeline. */
sealed interface WatchOutcome {
    /** Playback was started for the chosen file. */
    data object Watching : WatchOutcome

    /** The scenario failed; [messageKey] is an i18n key localized by the screen. */
    data class Failed(
        /** Message key. */
        val messageKey: String,
    ) : WatchOutcome
}
