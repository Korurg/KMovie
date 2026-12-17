package com.github.korurg.feature.playback

import com.github.korurg.feature.playback.domain.VlcAudioStream

/** Timing and audio settings of one playback session. */
data class PlaybackSessionOptions(
    /** Poll interval ms. */
    val pollIntervalMs: Long = PlaybackTiming.POLL_INTERVAL_MS,
    /** Persist every ms. */
    val persistEveryMs: Long = PlaybackTiming.PERSIST_INTERVAL_MS,
    /** Max failures. */
    val maxFailures: Int = PlaybackTiming.MAX_FAILURES,
    /**
     * The audio track passed at launch, 0-based among audio streams.
     *
     * The HTTP interface never names the playing stream, so the launch choice
     * is the anchor the later decoded-mark guesses are read against.
     */
    val initialAudioTrackIndex: Int? = null,
    /**
     * Handed the audio stream whenever the selection changes.
     *
     * The choice is recorded as it happens, not at the end ("adaptive choice
     * changed mid-session"), so cancelling the session loses nothing.
     */
    val audioStorage: suspend (VlcAudioStream?) -> Unit = { _ -> },
)
