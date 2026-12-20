package com.github.korurg.feature.title.domain

/** Outcome of watching a release from the title card. */
sealed interface TitleWatchOutcome {
    /** Playback was started. */
    data object Watching : TitleWatchOutcome

    /** The scenario failed; [messageKey] is an i18n key localized by the screen. */
    data class Failed(
        /** Message key. */
        val messageKey: String,
    ) : TitleWatchOutcome
}
