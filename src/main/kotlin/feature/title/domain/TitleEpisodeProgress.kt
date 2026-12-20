package com.github.korurg.feature.title.domain

/** How far one episode was watched. */
data class TitleEpisodeProgress(
    /** Position seconds. */
    val positionSeconds: Int,
    /** Duration seconds. */
    val durationSeconds: Int,
    /** Whether watched to the end. */
    val watchedToEnd: Boolean,
    /** Last watched at. */
    val lastWatchedAt: Long,
) {
    /** Watched fraction for the season overview. */
    val fraction: Float
        get() = when {
            watchedToEnd && positionSeconds <= 0 -> 1f
            durationSeconds <= 0 -> 0f
            else -> (positionSeconds.toFloat() / durationSeconds).coerceIn(0f, 1f)
        }

    /** Whether started. */
    val started: Boolean get() = watchedToEnd || positionSeconds > 0
}
