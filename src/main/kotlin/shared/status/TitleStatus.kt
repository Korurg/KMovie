package com.github.korurg.shared.status

/**
 * One collection section a title belongs to.
 *
 * A title has at most one status: the user sets it on the title card, and playback
 * events move it automatically (start -> [WATCHING], finish -> [WATCHED] or
 * [AWAITING]). Favourite is a separate mark, not a status.
 */
enum class TitleStatus {
    /** Watching now. */
    WATCHING,

    /** Watched to the end. */
    WATCHED,

    /** Every available episode is watched, next ones have not been released yet. */
    AWAITING,

    /** Planned to watch. */
    PLANNED,

    /** Dropped. */
    DROPPED,

    /** Postponed. */
    POSTPONED,
}
