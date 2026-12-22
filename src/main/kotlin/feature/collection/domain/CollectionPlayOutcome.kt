package com.github.korurg.feature.collection.domain

/** Outcome of a collection playback action. */
internal enum class CollectionPlayOutcome {
    /** Playback request was handed to the player. */
    STARTED,

    /** TorrServer is not running, so playback is unavailable. */
    UNAVAILABLE,

    /** The title has no watch history to continue or restart. */
    NO_HISTORY,

    /** Reading history or starting playback failed. */
    FAILED,
}
