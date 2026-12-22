package com.github.korurg.feature.playback.client

/**
 * Playback lifecycle hooks that update the collection status of a title.
 *
 * The player knows nothing about collection statuses; the wiring supplies callbacks
 * that write the watching status on start and settle the finished status at the end.
 */
class PlaybackStatusHooks(
    /** Invoked when a playback session of a title starts. */
    val onStarted: suspend (Long) -> Unit = {},
    /** Invoked when a playback file of a title reaches the end. */
    val onFinished: suspend (Long) -> Unit = {},
)
