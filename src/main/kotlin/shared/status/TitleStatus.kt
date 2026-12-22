package com.github.korurg.shared.status

/**
 * One collection section a title belongs to.
 *
 * A title has at most one status: the user sets it on the title card, and playback
 * events move it automatically (start -> [WATCHING], finish -> [WATCHED] or
 * [AWAITING]). Favourite is a separate mark, not a status.
 */
enum class TitleStatus(
    /** i18n key of the section label. */
    val labelKey: String,
) {
    /** Watching now. */
    WATCHING("collectionStatusWatching"),

    /** Watched to the end. */
    WATCHED("collectionStatusWatched"),

    /** Every available episode is watched, next ones have not been released yet. */
    AWAITING("collectionStatusAwaiting"),

    /** Planned to watch. */
    PLANNED("collectionStatusPlanned"),

    /** Dropped. */
    DROPPED("collectionStatusDropped"),

    /** Postponed. */
    POSTPONED("collectionStatusPostponed"),
}
