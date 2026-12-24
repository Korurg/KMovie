package com.github.korurg.feature.torrents.domain

/** Tracks the initial list loading phase of the torrents screen. */
internal class TorrentsLoadingState {
    private var initialListFinished = false

    /** Marks the first list request as finished; later polls keep the flag set. */
    fun onInitialListFinished() {
        initialListFinished = true
    }

    /** Whether the screen shows loading placeholders for [serverState]. */
    fun isLoading(serverState: TorrentsServerState): Boolean = isTorrentsLoading(initialListFinished, serverState)
}
