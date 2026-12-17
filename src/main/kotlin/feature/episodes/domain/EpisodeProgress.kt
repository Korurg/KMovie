package com.github.korurg.feature.episodes.domain

/**
 * How far one episode was watched.
 *
 * [watchedToEnd] and the playhead are independent: "watched" is a share of the length
 * and therefore a guess, so the last minutes are kept as a resume point even after the
 * episode counts as finished. [fraction] reports the guess for the season overview,
 * while [started] is what tells a half-watched episode from an untouched one.
 */
data class EpisodeProgress(
    /** Position seconds. */
    val positionSeconds: Int,
    /** Duration seconds. */
    val durationSeconds: Int,
    val watchedToEnd: Boolean,
    /** Last watched at. */
    val lastWatchedAt: Long,
) {
    val fraction: Float
        get() = when {
            watchedToEnd && positionSeconds <= 0 -> 1f
            durationSeconds <= 0 -> 0f
            else -> (positionSeconds.toFloat() / durationSeconds).coerceIn(0f, 1f)
        }

    val started: Boolean get() = watchedToEnd || positionSeconds > 0
}
