package com.github.korurg.feature.taste.domain

/**
 * Lifetime of one taste survey card.
 *
 * A card shown at `shownAt` expires 24 hours later. The first rating moves the expiry
 * to 24 hours after that rating; later rating edits leave the expiry unchanged.
 */
object TasteWindow {
    /** Card lifetime in milliseconds. */
    const val DURATION_MILLIS: Long = 24L * 60L * 60L * 1000L

    /** Expiry of a card shown at [shownAt]. */
    fun expiresAt(shownAt: Long): Long = shownAt + DURATION_MILLIS

    /**
     * Expiry after a rating at [ratedAt].
     *
     * When [previousRatedAt] is `null` this is the first rating and the card is
     * extended; otherwise [currentExpiresAt] stays as it is.
     */
    fun expiresAfterRating(currentExpiresAt: Long, previousRatedAt: Long?, ratedAt: Long): Long =
        if (previousRatedAt == null) expiresAt(ratedAt) else currentExpiresAt

    /** Whether a card expiring at [expiresAt] is still current at [now]. */
    fun isActive(expiresAt: Long, now: Long): Boolean = expiresAt > now
}
